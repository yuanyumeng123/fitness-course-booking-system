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
import com.jsu.gym.dto.BookingAuditRequest;
import com.jsu.gym.dto.BookingCreateRequest;
import com.jsu.gym.dto.BookingQuery;
import com.jsu.gym.dto.vo.BookingVO;
import com.jsu.gym.dto.vo.ConflictCheckVO;
import com.jsu.gym.entity.Booking;
import com.jsu.gym.entity.Course;
import com.jsu.gym.entity.CourseSchedule;
import com.jsu.gym.mapper.BookingMapper;
import com.jsu.gym.mapper.CourseMapper;
import com.jsu.gym.mapper.CourseScheduleMapper;
import com.jsu.gym.service.support.NameCache;
import com.jsu.gym.service.support.VoAssembler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

/**
 * 预约服务：业务闭环的核心（申请 → 冲突校验 → 审核 → 核销 → 评价）
 *
 * 并发安全设计：
 * 1) 名额扣减使用数据库条件更新（booked_count < capacity），天然互斥，杜绝超订；
 * 2) 预约唯一索引 (schedule_id, member_id) 兜底防重复提交；
 * 3) 状态流转统一走 BookingStatus.canTransferTo，非法流转直接拒绝（含并发下的二次校验）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BookingService {

    private static final DateTimeFormatter NO_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    private final BookingMapper bookingMapper;
    private final CourseScheduleMapper scheduleMapper;
    private final CourseMapper courseMapper;
    private final BookingRuleService ruleService;
    private final NameCache nameCache;
    private final VoAssembler assembler;
    private final GymProperties props;

    /* ------------------------------------------------------------------
     * 一、发起预约：冲突校验 → 原子占名额 → 落单
     * ------------------------------------------------------------------ */
    @Transactional(rollbackFor = Exception.class)
    public BookingVO create(BookingCreateRequest req) {
        Long memberId = UserContext.userId();
        CourseSchedule schedule = scheduleMapper.selectById(req.getScheduleId());
        if (schedule == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "时段不存在或已下架");
        }
        // 冲突检测 R1-R7
        ConflictCheckVO check = ruleService.checkBooking(schedule, memberId);
        if (!Boolean.TRUE.equals(check.getPass())) {
            throw new BusinessException(mapRule(check.getHitRule()), check.getMessage());
        }
        // 原子占用名额：并发下只有一个请求能成功
        int updated = scheduleMapper.increaseBookedCount(schedule.getScheduleId());
        if (updated == 0) {
            throw new BusinessException(ResultCode.SCHEDULE_FULL);
        }

        Booking b = new Booking();
        b.setBookingNo(generateBookingNo());
        b.setMemberId(memberId);
        b.setScheduleId(schedule.getScheduleId());
        b.setCourseId(schedule.getCourseId());
        b.setStatus(BookingStatus.PENDING.name());
        b.setBookTime(LocalDateTime.now());
        b.setRemark(req.getRemark());
        try {
            bookingMapper.insert(b);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            // 唯一索引兜底：并发重复提交
            throw new BusinessException(ResultCode.CONFLICT_DUPLICATE);
        }

        // 热度特征回流：预约量是推荐因素 4 的数据来源
        courseMapper.increaseHotScore(schedule.getCourseId(), 2);
        log.info("会员 {} 预约成功: bookingNo={}, scheduleId={}", memberId, b.getBookingNo(),
                schedule.getScheduleId());
        return toVO(b, schedule);
    }

    /** 规则编号 → 业务错误码，保证异常信息与规则编号一一对应，便于排查 */
    private ResultCode mapRule(String rule) {
        if (rule == null) {
            return ResultCode.SYSTEM_ERROR;
        }
        switch (rule) {
            case BookingRuleService.R1:
                return ResultCode.CONFLICT_VENUE;
            case BookingRuleService.R2:
                return ResultCode.CONFLICT_COACH;
            case BookingRuleService.R3:
                return ResultCode.CONFLICT_MEMBER_TIME;
            case BookingRuleService.R4:
                return ResultCode.SCHEDULE_FULL;
            case BookingRuleService.R5A:
                return ResultCode.SCHEDULE_CLOSED;
            case BookingRuleService.R5:
                return ResultCode.BOOKING_DEADLINE_PASSED;
            case BookingRuleService.R6:
                return ResultCode.CONFLICT_DAILY_LIMIT;
            case BookingRuleService.R7:
                return ResultCode.CONFLICT_DUPLICATE;
            case BookingRuleService.R8:
                return ResultCode.CANCEL_LIMIT_EXCEEDED;
            default:
                return ResultCode.BOOKING_STATUS_ILLEGAL;
        }
    }

    private String generateBookingNo() {
        // 秒级时间戳在并发下可能同秒重号（触发 uk_no 唯一键冲突报 500），加入毫秒降低碰撞概率
        return "BK" + LocalDateTime.now().format(NO_FMT)
                + ThreadLocalRandom.current().nextInt(1000, 9999);
    }

    /* ------------------------------------------------------------------
     * 二、查询
     * ------------------------------------------------------------------ */
    /** 我的预约：支持按状态/时间范围/关键词组合分页 */
    public PageResult<BookingVO> myBookings(BookingQuery q) {
        q.setMemberId(UserContext.userId());
        return pageQuery(q);
    }

    /** 组合条件分页查询：教练看自己课程的预约，管理员看全部 */
    public PageResult<BookingVO> pageQuery(BookingQuery q) {
        LoginUser lu = UserContext.mustGet();
        LambdaQueryWrapper<Booking> w = new LambdaQueryWrapper<>();
        if (q.getMemberId() != null) {
            w.eq(Booking::getMemberId, q.getMemberId());
        }
        if (q.getCourseId() != null) {
            w.eq(Booking::getCourseId, q.getCourseId());
        }
        if (q.getScheduleId() != null) {
            w.eq(Booking::getScheduleId, q.getScheduleId());
        }
        if (StringUtils.hasText(q.getStatus())) {
            List<String> sts = Arrays.stream(q.getStatus().split(","))
                    .map(String::trim).filter(StringUtils::hasText).collect(Collectors.toList());
            // 校验状态合法性，避免非法入参进入 SQL
            sts.forEach(BookingStatus::of);
            w.in(Booking::getStatus, sts);
        }
        if (q.getFrom() != null) {
            w.ge(Booking::getBookTime, q.getFrom().atStartOfDay());
        }
        if (q.getTo() != null) {
            w.le(Booking::getBookTime, q.getTo().atTime(LocalTime.MAX));
        }
        if (StringUtils.hasText(q.getKeyword())) {
            w.like(Booking::getBookingNo, q.getKeyword().trim());
        }
        // 教练维度：仅看本人所授课程的预约；会员只能看自己（上层已限制）
        if (lu.hasRole("COACH") && !lu.getRoles().contains("TEACH_ADMIN")
                && !lu.getRoles().contains("SYS_ADMIN")) {
            List<Long> scheduleIds = scheduleMapper.selectList(new LambdaQueryWrapper<CourseSchedule>()
                            .eq(CourseSchedule::getCoachId, lu.getUserId()))
                    .stream().map(CourseSchedule::getScheduleId).collect(Collectors.toList());
            if (scheduleIds.isEmpty()) {
                PageResult<BookingVO> empty = new PageResult<>();
                empty.setRecords(Collections.emptyList());
                return empty;
            }
            w.in(Booking::getScheduleId, scheduleIds);
        }
        w.orderByDesc(Booking::getBookingId);

        Page<Booking> page = bookingMapper.selectPage(
                new Page<>(q.getPageNum() == null ? 1 : q.getPageNum(),
                        q.getPageSize() == null ? 10 : q.getPageSize()), w);
        // 批量装配 VO：逐条 toVO 会对每条记录发起 schedule/course 多次 selectById（N+1），
        // 分页 10 条原本要 20+ 次查询，这里收敛为 2 次批量查询
        PageResult<BookingVO> result = new PageResult<>();
        result.setRecords(toVOList(page.getRecords()));
        result.setTotal(page.getTotal());
        result.setPageNum(page.getCurrent());
        result.setPageSize(page.getSize());
        result.setPages(page.getPages());
        return result;
    }

    public BookingVO detail(Long bookingId) {
        Booking b = mustGet(bookingId);
        checkReadable(b);
        return toVO(b);
    }

    /* ------------------------------------------------------------------
     * 三、取消：释放名额 + 状态流转校验
     * ------------------------------------------------------------------ */
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long bookingId, String reason) {
        Booking b = mustGet(bookingId);
        LoginUser lu = UserContext.mustGet();
        boolean isOwner = b.getMemberId().equals(lu.getUserId());
        boolean isStaff = lu.hasRole("TEACH_ADMIN") || lu.hasRole("SYS_ADMIN")
                || lu.hasRole("COACH");
        if (!isOwner && !isStaff) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
        if (isOwner && !isStaff) {
            int weekly = bookingMapper.countWeeklyCancelled(lu.getUserId());
            if (weekly >= props.getBooking().getWeeklyCancelLimit()) {
                throw new BusinessException(ResultCode.CANCEL_LIMIT_EXCEEDED);
            }
        }

        CourseSchedule s = scheduleMapper.selectById(b.getScheduleId());
        if (s != null && LocalDateTime.now().isAfter(s.getStartTime())) {
            throw new BusinessException(ResultCode.BOOKING_STATUS_ILLEGAL, "课程已开始，无法取消");
        }
        BookingStatus from = BookingStatus.of(b.getStatus());
        if (!from.canTransferTo(BookingStatus.CANCELLED)) {
            throw new BusinessException(ResultCode.BOOKING_STATUS_ILLEGAL,
                    "当前状态（" + from.getLabel() + "）不允许取消");
        }

        // CAS 条件更新：并发下仅一个请求能取消成功，避免名额被重复释放
        int updated = bookingMapper.casUpdateStatus(bookingId, from.name(),
                BookingStatus.CANCELLED.name(), LocalDateTime.now(),
                StringUtils.hasText(reason) ? reason : "会员主动取消", null, null, null);
        if (updated == 0) {
            throw new BusinessException(ResultCode.BOOKING_STATUS_ILLEGAL,
                    "预约状态已被其他操作变更，请刷新后重试");
        }
        // 释放名额，让候补会员可以预约
        scheduleMapper.decreaseBookedCount(b.getScheduleId());
        log.info("预约取消: bookingNo={}, 操作人={}", b.getBookingNo(), lu.getUsername());
    }

    /* ------------------------------------------------------------------
     * 四、审核：教练确认 / 驳回
     * ------------------------------------------------------------------ */
    @Transactional(rollbackFor = Exception.class)
    public void audit(BookingAuditRequest req) {
        Booking b = mustGet(req.getBookingId());
        CourseSchedule s = scheduleMapper.selectById(b.getScheduleId());
        LoginUser lu = UserContext.mustGet();
        boolean isCoachOfSchedule = s != null && s.getCoachId().equals(lu.getUserId());
        if (!isCoachOfSchedule && !lu.hasRole("TEACH_ADMIN") && !lu.hasRole("SYS_ADMIN")) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只能审核本人所授课程的预约");
        }
        BookingStatus from = BookingStatus.of(b.getStatus());
        BookingStatus to = Boolean.TRUE.equals(req.getApproved())
                ? BookingStatus.CONFIRMED : BookingStatus.REJECTED;
        if (!from.canTransferTo(to)) {
            throw new BusinessException(ResultCode.BOOKING_STATUS_ILLEGAL,
                    "预约当前状态为「" + from.getLabel() + "」，不能变更为「" + to.getLabel() + "」");
        }

        // CAS 条件更新：仅当状态仍为 PENDING 时流转，防止与并发取消/审核冲突
        int updated = bookingMapper.casUpdateStatus(b.getBookingId(), from.name(), to.name(),
                null, null, LocalDateTime.now(), lu.getUserId(), req.getRemark());
        if (updated == 0) {
            throw new BusinessException(ResultCode.BOOKING_STATUS_ILLEGAL,
                    "预约状态已被其他操作变更，请刷新后重试");
        }

        if (to == BookingStatus.REJECTED) {
            // 驳回释放名额
            scheduleMapper.decreaseBookedCount(b.getScheduleId());
        }
        log.info("预约审核: bookingNo={}, 结论={}, 审核人={}", b.getBookingNo(), to, lu.getUsername());
    }

    /* ------------------------------------------------------------------
     * 五、定时任务：超时未签到自动置为爽约，保证状态机收敛
     * ------------------------------------------------------------------ */
    @Scheduled(cron = "0 */10 * * * ?")
    @Transactional(rollbackFor = Exception.class)
    public void markNoShow() {
        // 课程结束 60 分钟后仍未核销 → 爽约（与教练核销窗口 end+60min 对齐，
        // 避免核销窗口内预约先被置为爽约导致核销失败）；直接用 SQL 关联筛选过期记录，
        // 避免全量拉取 CONFIRMED 预约再逐条回表查询排期（N+1）
        LocalDateTime deadline = LocalDateTime.now().minusMinutes(60);
        List<Booking> list = bookingMapper.selectExpiredConfirmed(deadline);
        int count = 0;
        for (Booking b : list) {
            // CAS 条件更新：仅当状态仍为 CONFIRMED 时置为爽约，
            // 避免与并发的核销/取消操作冲突导致名额被重复释放
            int updated = bookingMapper.casUpdateStatus(b.getBookingId(),
                    BookingStatus.CONFIRMED.name(), BookingStatus.NOSHOW.name(),
                    null, null, null, null, "课程结束后仍未签到，系统自动标记爽约");
            if (updated > 0) {
                scheduleMapper.decreaseBookedCount(b.getScheduleId());
                count++;
            }
        }
        if (count > 0) {
            log.info("爽约自动标记完成，共处理 {} 条", count);
        }
    }

    /* ------------------------------------------------------------------
     * 六、内部工具
     * ------------------------------------------------------------------ */
    public Booking mustGet(Long bookingId) {
        Booking b = bookingMapper.selectById(bookingId);
        if (b == null) {
            throw new BusinessException(ResultCode.BOOKING_NOT_FOUND);
        }
        return b;
    }

    /** 会员只能读自己的预约 */
    public void checkReadable(Booking b) {
        LoginUser lu = UserContext.mustGet();
        boolean owner = b.getMemberId().equals(lu.getUserId());
        boolean staff = lu.hasRole("COACH") || lu.hasRole("TEACH_ADMIN") || lu.hasRole("SYS_ADMIN");
        if (!owner && !staff) {
            throw new BusinessException(ResultCode.BOOKING_NOT_OWNED);
        }
    }

    public BookingVO toVO(Booking b) {
        return toVO(b, scheduleMapper.selectById(b.getScheduleId()));
    }

    public BookingVO toVO(Booking b, CourseSchedule s) {
        return toVO(b, s, b.getCourseId() == null ? null : courseMapper.selectById(b.getCourseId()));
    }

    public BookingVO toVO(Booking b, CourseSchedule s, Course c) {
        String memberName = nameCache.user(b.getMemberId());
        String coachName = s == null ? null : nameCache.user(s.getCoachId());
        String venueName = s == null ? null : nameCache.venue(s.getVenueId());
        return assembler.toBookingVO(b, s, c, memberName, coachName, venueName);
    }

    /** 批量装配 VO：先按 ID 批量查时段与课程，再逐条组装，避免 N+1 查询 */
    private List<BookingVO> toVOList(List<Booking> bookings) {
        if (bookings == null || bookings.isEmpty()) {
            return new ArrayList<>();
        }
        Set<Long> scheduleIds = bookings.stream()
                .map(Booking::getScheduleId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, CourseSchedule> scheduleMap = scheduleIds.isEmpty() ? Collections.emptyMap()
                : scheduleMapper.selectBatchIds(scheduleIds).stream()
                    .collect(Collectors.toMap(CourseSchedule::getScheduleId, s -> s, (a, b2) -> a));
        Set<Long> courseIds = bookings.stream()
                .map(Booking::getCourseId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Course> courseMap = courseIds.isEmpty() ? Collections.emptyMap()
                : courseMapper.selectBatchIds(courseIds).stream()
                    .collect(Collectors.toMap(Course::getCourseId, c -> c, (a, b2) -> a));
        return bookings.stream()
                .map(b -> toVO(b, scheduleMap.get(b.getScheduleId()), courseMap.get(b.getCourseId())))
                .collect(Collectors.toList());
    }

    /** 教练工作台：待审核数量 */
    public int pendingCount(Long coachId) {
        return bookingMapper.countPendingByCoach(coachId);
    }

    /** 统计用：状态分布 */
    public Map<String, Long> statusDistribution() {
        Map<String, Long> map = new LinkedHashMap<>();
        for (Map<String, Object> row : bookingMapper.countByStatus()) {
            map.put(String.valueOf(row.get("status")), ((Number) row.get("cnt")).longValue());
        }
        return map;
    }

    public long countToday() {
        Long n = bookingMapper.selectCount(new LambdaQueryWrapper<Booking>()
                .ge(Booking::getCreateTime, LocalDate.now().atStartOfDay()));
        return n == null ? 0 : n;
    }

}
