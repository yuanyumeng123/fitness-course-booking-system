package com.jsu.gym.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jsu.gym.common.BusinessException;
import com.jsu.gym.common.PageResult;
import com.jsu.gym.common.ResultCode;
import com.jsu.gym.common.config.GymProperties;
import com.jsu.gym.common.enums.BookingStatus;
import com.jsu.gym.common.security.LoginUser;
import com.jsu.gym.common.security.UserContext;
import com.jsu.gym.dto.CheckinQuery;
import com.jsu.gym.dto.vo.CheckinVO;
import com.jsu.gym.entity.Booking;
import com.jsu.gym.entity.CheckinRecord;
import com.jsu.gym.entity.CourseSchedule;
import com.jsu.gym.entity.LearningRecord;
import com.jsu.gym.mapper.*;
import com.jsu.gym.service.support.NameCache;
import com.jsu.gym.service.support.VoAssembler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 签到核销服务：签到窗口校验 + 学习记录自动生成 + 异常（迟到/补签/未到）处理
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CheckinService {

    private final CheckinRecordMapper checkinMapper;
    private final BookingMapper bookingMapper;
    private final CourseScheduleMapper scheduleMapper;
    private final CourseMapper courseMapper;
    private final LearningRecordMapper learningRecordMapper;
    private final GymProperties props;
    private final NameCache nameCache;
    private final VoAssembler assembler;

    /* ---------------- 会员自助签到 ---------------- */
    @Transactional(rollbackFor = Exception.class)
    public CheckinVO selfCheckin(Long bookingId) {
        LoginUser lu = UserContext.mustGet();
        Booking b = mustBooking(bookingId);
        if (!b.getMemberId().equals(lu.getUserId())) {
            throw new BusinessException(ResultCode.BOOKING_NOT_OWNED);
        }
        CourseSchedule s = scheduleMapper.selectById(b.getScheduleId());
        if (s == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "时段不存在");
        }
        assertStatus(b, BookingStatus.CONFIRMED, "签到");
        assertWindow(s, true);

        LocalDateTime now = LocalDateTime.now();
        String status = now.isAfter(s.getStartTime()) ? "LATE" : "ON_TIME";
        return doCheckin(b, s, "SELF", status, null, null, "会员自助签到");
    }

    /* ---------------- 教练核销（扫码/工号确认） ---------------- */
    @Transactional(rollbackFor = Exception.class)
    public CheckinVO verifyByStaff(Long bookingId, String remark) {
        LoginUser lu = UserContext.mustGet();
        Booking b = mustBooking(bookingId);
        CourseSchedule s = scheduleMapper.selectById(b.getScheduleId());
        assertCoachAuthority(lu, s);
        assertStatus(b, BookingStatus.CONFIRMED, "核销");
        assertWindow(s, false);

        LocalDateTime now = LocalDateTime.now();
        // 课程结束后才核销 → 记为补签
        String type = now.isAfter(s.getEndTime()) ? "MAKEUP" : "STAFF";
        String status = now.isAfter(s.getEndTime()) ? "MAKEUP"
                : (now.isAfter(s.getStartTime()) ? "LATE" : "ON_TIME");
        return doCheckin(b, s, type, status, lu.getUserId(), remark,
                StringUtils.hasText(remark) ? remark : "教练核销");
    }

    /* ---------------- 人工补签（异常处理） ---------------- */
    @Transactional(rollbackFor = Exception.class)
    public CheckinVO makeup(Long bookingId, String remark) {
        LoginUser lu = UserContext.mustGet();
        Booking b = mustBooking(bookingId);
        CourseSchedule s = scheduleMapper.selectById(b.getScheduleId());
        assertCoachAuthority(lu, s);
        if (BookingStatus.FINISHED.name().equals(b.getStatus())) {
            throw new BusinessException(ResultCode.CHECKIN_ALREADY_DONE);
        }
        if (BookingStatus.CANCELLED.name().equals(b.getStatus())
                || BookingStatus.REJECTED.name().equals(b.getStatus())) {
            throw new BusinessException(ResultCode.BOOKING_STATUS_ILLEGAL, "已取消或已驳回的预约不支持补签");
        }
        // 业务闭环要求"审核确认 → 服务核销"：待审核预约必须先完成审核，不允许补签直接跳到已完成
        if (BookingStatus.PENDING.name().equals(b.getStatus())) {
            throw new BusinessException(ResultCode.BOOKING_STATUS_ILLEGAL,
                    "预约尚在待审核状态，请先完成审核确认再核销");
        }
        if (!StringUtils.hasText(remark)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "补签必须填写原因");
        }
        return doCheckin(b, s, "MAKEUP", "MAKEUP", lu.getUserId(), remark, remark);
    }

    /* ---------------- 公共落库逻辑 ---------------- */
    private CheckinVO doCheckin(Booking b, CourseSchedule s, String type, String status,
                                Long operatorId, String remark, String logText) {
        CheckinRecord exist = checkinMapper.selectOne(new LambdaQueryWrapper<CheckinRecord>()
                .eq(CheckinRecord::getBookingId, b.getBookingId()));
        if (exist != null) {
            throw new BusinessException(ResultCode.CHECKIN_ALREADY_DONE);
        }

        CheckinRecord r = new CheckinRecord();
        r.setBookingId(b.getBookingId());
        r.setMemberId(b.getMemberId());
        r.setScheduleId(b.getScheduleId());
        r.setCheckinTime(LocalDateTime.now());
        r.setCheckinType(type);
        r.setOperatorId(operatorId);
        r.setDevice("WEB");
        r.setStatus(status);
        r.setRemark(remark);
        try {
            checkinMapper.insert(r);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            // 唯一索引 uk_booking 兜底：并发重复核销/补签时给出友好提示而不是 500
            throw new BusinessException(ResultCode.CHECKIN_ALREADY_DONE);
        }

        // 补签爽约记录时名额此前已被释放，先重新占用（满员则补签失败并整体回滚）
        if (BookingStatus.NOSHOW.name().equals(b.getStatus())
                && scheduleMapper.increaseBookedCount(b.getScheduleId()) == 0) {
            throw new BusinessException(ResultCode.SCHEDULE_FULL, "该时段名额已满，无法补签");
        }
        // 核销即完成服务：预约状态收敛为已完成，并自动生成学习记录骨架。
        // CAS 条件更新：仅当状态未被并发操作（取消/爽约/重复核销）变更时生效
        int updated = bookingMapper.casUpdateStatus(b.getBookingId(), b.getStatus(),
                BookingStatus.FINISHED.name(), null, null, null, null, null);
        if (updated == 0) {
            throw new BusinessException(ResultCode.BOOKING_STATUS_ILLEGAL,
                    "预约状态已被其他操作变更，请刷新后重试");
        }

        LearningRecord lr = learningRecordMapper.selectOne(new LambdaQueryWrapper<LearningRecord>()
                .eq(LearningRecord::getBookingId, b.getBookingId()));
        if (lr == null) {
            lr = new LearningRecord();
            lr.setBookingId(b.getBookingId());
            lr.setMemberId(b.getMemberId());
            lr.setCourseId(b.getCourseId());
            lr.setActualDuration(java.time.Duration.between(s.getStartTime(), s.getEndTime()).toMinutes() > 0
                    ? (int) java.time.Duration.between(s.getStartTime(), s.getEndTime()).toMinutes() : 60);
            lr.setIntensity(2);
            lr.setCompleteTime(LocalDateTime.now());
            learningRecordMapper.insert(lr);
        }

        log.info("{}: bookingNo={}, 类型={}, 结果={}", logText, b.getBookingNo(), type, status);
        return toVO(r);
    }

    /* ---------------- 查询 ---------------- */
    public PageResult<CheckinVO> pageQuery(CheckinQuery q) {
        LoginUser lu = UserContext.mustGet();
        LambdaQueryWrapper<CheckinRecord> w = new LambdaQueryWrapper<>();
        if (q.getMemberId() != null) {
            w.eq(CheckinRecord::getMemberId, q.getMemberId());
        }
        if (q.getScheduleId() != null) {
            w.eq(CheckinRecord::getScheduleId, q.getScheduleId());
        }
        if (StringUtils.hasText(q.getStatus())) {
            w.eq(CheckinRecord::getStatus, q.getStatus());
        }
        if (q.getFrom() != null) {
            w.ge(CheckinRecord::getCheckinTime, q.getFrom().atStartOfDay());
        }
        if (q.getTo() != null) {
            w.le(CheckinRecord::getCheckinTime, q.getTo().atTime(LocalTime.MAX));
        }
        // 会员只能看自己的签到记录
        if (lu.hasRole("MEMBER") && !lu.hasRole("COACH")
                && !lu.hasRole("TEACH_ADMIN") && !lu.hasRole("SYS_ADMIN")) {
            w.eq(CheckinRecord::getMemberId, lu.getUserId());
        } else if (lu.hasRole("COACH") && !lu.hasRole("TEACH_ADMIN")
                && !lu.hasRole("SYS_ADMIN")) {
            List<Long> ids = scheduleMapper.selectList(new LambdaQueryWrapper<CourseSchedule>()
                            .eq(CourseSchedule::getCoachId, lu.getUserId()))
                    .stream().map(CourseSchedule::getScheduleId).collect(Collectors.toList());
            if (ids.isEmpty()) {
                PageResult<CheckinVO> empty = new PageResult<>();
                empty.setRecords(Collections.emptyList());
                return empty;
            }
            w.in(CheckinRecord::getScheduleId, ids);
        }
        w.orderByDesc(CheckinRecord::getCheckinId);
        Page<CheckinRecord> page = checkinMapper.selectPage(
                new Page<>(q.getPageNum() == null ? 1 : q.getPageNum(),
                        q.getPageSize() == null ? 10 : q.getPageSize()), w);
        return PageResult.of(page, this::toVO);
    }

    /** 我的学习记录 */
    public PageResult<com.jsu.gym.dto.vo.LearningRecordVO> myLearningRecords(int pageNum, int pageSize) {
        Long memberId = UserContext.userId();
        Page<LearningRecord> page = learningRecordMapper.selectPage(new Page<>(pageNum, pageSize),
                new LambdaQueryWrapper<LearningRecord>()
                        .eq(LearningRecord::getMemberId, memberId)
                        .orderByDesc(LearningRecord::getRecordId));
        Map<Long, String> courseNames = nameCache.courseNames(page.getRecords().stream()
                .map(LearningRecord::getCourseId).collect(Collectors.toList()));
        return PageResult.of(page, r -> {
            com.jsu.gym.dto.vo.LearningRecordVO vo = new com.jsu.gym.dto.vo.LearningRecordVO();
            vo.setRecordId(r.getRecordId());
            vo.setBookingId(r.getBookingId());
            vo.setMemberId(r.getMemberId());
            vo.setCourseId(r.getCourseId());
            vo.setCourseName(courseNames.get(r.getCourseId()));
            vo.setActualDuration(r.getActualDuration());
            vo.setCalorieBurn(r.getCalorieBurn());
            vo.setIntensity(r.getIntensity());
            vo.setNotes(r.getNotes());
            vo.setCoachComment(r.getCoachComment());
            vo.setCompleteTime(r.getCompleteTime());
            return vo;
        });
    }

    /** 教练填写训练点评（学习记录补充） */
    @Transactional(rollbackFor = Exception.class)
    public void comment(Long bookingId, String comment) {
        LoginUser lu = UserContext.mustGet();
        Booking b = mustBooking(bookingId);
        CourseSchedule s = scheduleMapper.selectById(b.getScheduleId());
        assertCoachAuthority(lu, s);
        LearningRecord lr = learningRecordMapper.selectOne(new LambdaQueryWrapper<LearningRecord>()
                .eq(LearningRecord::getBookingId, bookingId));
        if (lr == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "该预约暂无学习记录，请先核销");
        }
        LearningRecord upd = new LearningRecord();
        upd.setRecordId(lr.getRecordId());
        upd.setCoachComment(comment);
        learningRecordMapper.updateById(upd);
    }

    /* ---------------- 私有校验 ---------------- */
    private Booking mustBooking(Long bookingId) {
        Booking b = bookingMapper.selectById(bookingId);
        if (b == null) {
            throw new BusinessException(ResultCode.BOOKING_NOT_FOUND);
        }
        return b;
    }

    private void assertStatus(Booking b, BookingStatus expect, String action) {
        if (!expect.name().equals(b.getStatus())) {
            throw new BusinessException(ResultCode.BOOKING_STATUS_ILLEGAL,
                    "预约当前状态为「" + assembler.bookingStatusLabel(b.getStatus()) + "」，不能" + action);
        }
    }

    /** 签到窗口：开课前 N 分钟 ~ 开课后 M 分钟（核销可放宽至课程结束后） */
    private void assertWindow(CourseSchedule s, boolean strict) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime open = s.getStartTime()
                .minusMinutes(props.getCheckin().getWindowOpenBeforeMinutes());
        LocalDateTime close = strict
                ? s.getStartTime().plusMinutes(props.getCheckin().getWindowCloseAfterMinutes())
                : s.getEndTime().plusMinutes(60);
        if (now.isBefore(open)) {
            throw new BusinessException(ResultCode.CHECKIN_WINDOW_CLOSED,
                    "签到尚未开始，" + open + " 后可签到");
        }
        if (now.isAfter(close)) {
            throw new BusinessException(ResultCode.CHECKIN_WINDOW_CLOSED,
                    strict ? "签到窗口已关闭，请联系教练核销或申请补签" : "已超出核销时限，请使用补签");
        }
    }

    private void assertCoachAuthority(LoginUser lu, CourseSchedule s) {
        boolean isCoach = s != null && s.getCoachId().equals(lu.getUserId());
        if (!isCoach && !lu.hasRole("TEACH_ADMIN") && !lu.hasRole("SYS_ADMIN")) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只有授课教练或教学管理人员可以核销");
        }
    }

    private CheckinVO toVO(CheckinRecord r) {
        CheckinVO vo = new CheckinVO();
        vo.setCheckinId(r.getCheckinId());
        vo.setBookingId(r.getBookingId());
        vo.setMemberId(r.getMemberId());
        vo.setMemberName(nameCache.user(r.getMemberId()));
        vo.setScheduleId(r.getScheduleId());
        vo.setCheckinTime(r.getCheckinTime());
        vo.setCheckinType(r.getCheckinType());
        vo.setCheckinTypeLabel(assembler.checkinTypeLabel(r.getCheckinType()));
        vo.setStatus(r.getStatus());
        vo.setStatusLabel(assembler.checkinStatusLabel(r.getStatus()));
        vo.setRemark(r.getRemark());
        Booking b = bookingMapper.selectById(r.getBookingId());
        if (b != null) {
            vo.setBookingNo(b.getBookingNo());
            vo.setCourseId(b.getCourseId());
            vo.setCourseName(nameCache.courseNames(List.of(b.getCourseId())).get(b.getCourseId()));
        }
        return vo;
    }
}
