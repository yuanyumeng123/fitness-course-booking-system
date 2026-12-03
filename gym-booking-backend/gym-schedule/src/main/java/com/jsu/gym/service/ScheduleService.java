package com.jsu.gym.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jsu.gym.common.BusinessException;
import com.jsu.gym.common.ResultCode;
import com.jsu.gym.common.config.GymProperties;
import com.jsu.gym.common.security.LoginUser;
import com.jsu.gym.common.security.UserContext;
import com.jsu.gym.dto.ScheduleSaveRequest;
import com.jsu.gym.dto.vo.ScheduleVO;
import com.jsu.gym.entity.Course;
import com.jsu.gym.entity.CourseSchedule;
import com.jsu.gym.mapper.CourseMapper;
import com.jsu.gym.mapper.CourseScheduleMapper;
import com.jsu.gym.mapper.GymVenueMapper;
import com.jsu.gym.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 时段服务：开放时段的创建、修改、关闭，配置期即做冲突校验。
 * 归属约束：教练只能操作本人所授课程的时段，教学管理人员与系统管理员不受限。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ScheduleService {

    private final CourseScheduleMapper scheduleMapper;
    private final CourseMapper courseMapper;
    private final SysUserMapper userMapper;
    private final GymVenueMapper venueMapper;
    private final BookingRuleService ruleService;
    private final GymProperties props;

    @Transactional(rollbackFor = Exception.class)
    public Long create(ScheduleSaveRequest req) {
        LoginUser lu = UserContext.mustGet();
        Course course = courseMapper.selectById(req.getCourseId());
        if (course == null || (course.getDeleted() != null && course.getDeleted() == 1)) {
            throw new BusinessException(ResultCode.NOT_FOUND, "课程不存在");
        }
        // 归属校验：非管理角色只能为自己所授的课程配置时段
        if (!isStaff(lu) && !lu.getUserId().equals(course.getCoachId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只能为本人所授课程配置开放时段");
        }
        if (!req.getEndTime().isAfter(req.getStartTime())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "结束时间必须晚于开始时间");
        }
        Long venueId = req.getVenueId() != null ? req.getVenueId() : course.getVenueId();
        Long coachId = resolveCoachId(lu, course.getCoachId(), req.getCoachId());
        if (venueId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "场地不能为空，请先为课程指定默认场地");
        }

        // 并发防护：先以 FOR UPDATE 锁定教练与场地锚点行，串行化同一教练/场地的时段配置，
        // 封死 check-then-insert 的竞态窗口。唯一索引 uk_venue_slot/uk_coach_slot 只能拦截
        // 「完全相同的开始时间」，防不住时间窗重叠（如 10:30-11:30 与已有 10:00-11:00），
        // 故以锚点行锁为主、唯一索引为兜底。加锁顺序固定为先教练后场地，避免死锁。
        if (userMapper.lockRow(coachId) == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "教练不存在");
        }
        if (venueMapper.lockRow(venueId) == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "场地不存在");
        }

        // 配置期冲突校验：场地 / 教练
        var check = ruleService.checkScheduleConfig(venueId, coachId,
                req.getStartTime(), req.getEndTime(), null);
        if (!Boolean.TRUE.equals(check.getPass())) {
            throw new BusinessException(ResultCode.DATA_CONFLICT,
                    check.getMessage() + "（规则 " + check.getHitRule() + "）");
        }

        CourseSchedule s = new CourseSchedule();
        s.setCourseId(course.getCourseId());
        s.setCoachId(coachId);
        s.setVenueId(venueId);
        s.setStartTime(req.getStartTime());
        s.setEndTime(req.getEndTime());
        s.setCapacity(req.getCapacity() != null ? req.getCapacity() : course.getCapacity());
        s.setBookedCount(0);
        s.setBookingDeadline(req.getBookingDeadline() != null ? req.getBookingDeadline()
                : req.getStartTime().minusMinutes(props.getBooking().getDeadlineBeforeStartMinutes()));
        s.setStatus(1);
        s.setRemark(req.getRemark());
        s.setVersion(0);
        try {
            scheduleMapper.insert(s);
        } catch (DuplicateKeyException e) {
            // 前置锚点行锁已串行化同一教练/场地的配置；此处唯一索引兜底
            // 「完全相同开始时间」的极端场景，后插入的一方收到友好提示而不是 500
            throw new BusinessException(ResultCode.DATA_CONFLICT,
                    "该时段与并发提交的其他时段冲突（同一时刻同一场地/教练仅允许一个开放时段）");
        }
        log.info("新增开放时段: scheduleId={}, courseId={}, coachId={}, {} ~ {}",
                s.getScheduleId(), course.getCourseId(), coachId, s.getStartTime(), s.getEndTime());
        return s.getScheduleId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long scheduleId, ScheduleSaveRequest req) {
        LoginUser lu = UserContext.mustGet();
        CourseSchedule exist = scheduleMapper.selectById(scheduleId);
        if (exist == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "时段不存在");
        }
        assertScheduleAuthority(lu, exist);
        if (exist.getBookedCount() != null && exist.getBookedCount() > 0) {
            throw new BusinessException(ResultCode.BOOKING_STATUS_ILLEGAL,
                    "该时段已有会员预约，不能直接修改，请先关闭并新建时段");
        }
        if (!req.getEndTime().isAfter(req.getStartTime())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "结束时间必须晚于开始时间");
        }
        Long venueId = req.getVenueId() != null ? req.getVenueId() : exist.getVenueId();
        Long coachId = resolveCoachId(lu, exist.getCoachId(), req.getCoachId());
        if (venueId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "场地不能为空");
        }
        // 与 create() 相同的锚点行锁：串行化同一教练/场地的时段变更，防止并发修改产生时间窗重叠
        if (userMapper.lockRow(coachId) == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "教练不存在");
        }
        if (venueMapper.lockRow(venueId) == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "场地不存在");
        }
        var check = ruleService.checkScheduleConfig(venueId, coachId,
                req.getStartTime(), req.getEndTime(), scheduleId);
        if (!Boolean.TRUE.equals(check.getPass())) {
            throw new BusinessException(ResultCode.DATA_CONFLICT,
                    check.getMessage() + "（规则 " + check.getHitRule() + "）");
        }
        CourseSchedule s = new CourseSchedule();
        s.setScheduleId(scheduleId);
        s.setStartTime(req.getStartTime());
        s.setEndTime(req.getEndTime());
        s.setVenueId(venueId);
        s.setCoachId(coachId);
        if (req.getCapacity() != null) {
            // 空安全：bookedCount 理论上非空（NOT NULL DEFAULT 0），仍防御性处理避免自动拆箱 NPE
            if (exist.getBookedCount() != null && req.getCapacity() < exist.getBookedCount()) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "新容量不能小于已预约人数");
            }
            s.setCapacity(req.getCapacity());
        }
        s.setBookingDeadline(req.getBookingDeadline());
        s.setRemark(req.getRemark());
        scheduleMapper.updateById(s);
    }

    /** 关闭时段：仅当没有有效预约时才允许关闭 */
    @Transactional(rollbackFor = Exception.class)
    public void close(Long scheduleId, String reason) {
        LoginUser lu = UserContext.mustGet();
        CourseSchedule exist = scheduleMapper.selectById(scheduleId);
        if (exist == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "时段不存在");
        }
        assertScheduleAuthority(lu, exist);
        if (exist.getBookedCount() != null && exist.getBookedCount() > 0) {
            throw new BusinessException(ResultCode.BOOKING_STATUS_ILLEGAL,
                    "该时段已有 " + exist.getBookedCount() + " 条有效预约，请先处理预约后再关闭");
        }
        CourseSchedule s = new CourseSchedule();
        s.setScheduleId(scheduleId);
        s.setStatus(0);
        s.setRemark(reason);
        scheduleMapper.updateById(s);
        log.info("关闭时段: scheduleId={}, 操作人={}, 原因={}", scheduleId, lu.getUserId(), reason);
    }

    /** 预检：供前端点击预约前调用 */
    public com.jsu.gym.dto.vo.ConflictCheckVO preCheck(Long scheduleId, Long memberId) {
        return ruleService.preCheck(scheduleId, memberId);
    }

    public CourseSchedule mustGet(Long scheduleId) {
        CourseSchedule s = scheduleMapper.selectById(scheduleId);
        if (s == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "时段不存在");
        }
        return s;
    }

    public long countByCoach(Long coachId) {
        Long n = scheduleMapper.selectCount(new LambdaQueryWrapper<CourseSchedule>()
                .eq(CourseSchedule::getCoachId, coachId));
        return n == null ? 0 : n;
    }

    /* ------------------------------------------------------------------
     * 归属校验
     * ------------------------------------------------------------------ */

    /** 教学管理人员 / 系统管理员可跨教练管理时段 */
    private boolean isStaff(LoginUser lu) {
        return lu.hasRole("TEACH_ADMIN") || lu.hasRole("SYS_ADMIN");
    }

    private void assertScheduleAuthority(LoginUser lu, CourseSchedule s) {
        if (isStaff(lu)) {
            return;
        }
        if (s.getCoachId() == null || !s.getCoachId().equals(lu.getUserId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只能操作本人所授课程的时段");
        }
    }

    /** 授课教练只能在课程默认教练与自己一致时沿用，不允许把时段挂到其他教练名下 */
    private Long resolveCoachId(LoginUser lu, Long courseCoachId, Long reqCoachId) {
        if (reqCoachId == null || reqCoachId.equals(courseCoachId)) {
            return courseCoachId;
        }
        if (!isStaff(lu)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "不能将时段归属到其他教练名下");
        }
        return reqCoachId;
    }
}
