package com.jsu.gym.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jsu.gym.common.config.GymProperties;
import com.jsu.gym.common.enums.BookingStatus;
import com.jsu.gym.dto.vo.ConflictCheckVO;
import com.jsu.gym.entity.Booking;
import com.jsu.gym.entity.CourseSchedule;
import com.jsu.gym.mapper.BookingMapper;
import com.jsu.gym.mapper.CourseScheduleMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 预约规则引擎（对应 PRJ-2026-013 详细设计 冲突检测规则表）
 *
 * R1 场地占用冲突        R2 教练时间冲突       R3 会员时间冲突
 * R4 名额已满            R5 未开放/超截止时间   R6 超出每日预约上限
 * R7 重复预约同一时段     R8 本周取消次数超限
 *
 * 设计要点：校验逻辑与业务动作分离，配置时段与发起预约复用同一套规则，
 * 保证「配置期」与「预约期」判定口径一致，避免出现配得进、约不上的矛盾。
 */
@Service
@RequiredArgsConstructor
public class BookingRuleService {

    /** 命中规则 → 输出给前端展示 */
    public static final String R1 = "R1";
    public static final String R2 = "R2";
    public static final String R3 = "R3";
    public static final String R4 = "R4";
    /** R5-A：时段未开放（对应错误码 3001 SCHEDULE_CLOSED） */
    public static final String R5A = "R5A";
    /** R5-B：已超过预约截止时间（对应错误码 3003 BOOKING_DEADLINE_PASSED） */
    public static final String R5 = "R5";
    public static final String R6 = "R6";
    public static final String R7 = "R7";
    public static final String R8 = "R8";

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final CourseScheduleMapper scheduleMapper;
    private final BookingMapper bookingMapper;
    private final GymProperties props;

    /**
     * 配置期校验：场地/教练在同一时间窗是否已被占用（R1 / R2）
     *
     * @param excludeScheduleId 修改场景下排除自身
     */
    public ConflictCheckVO checkScheduleConfig(Long venueId, Long coachId,
                                               java.time.LocalDateTime start,
                                               java.time.LocalDateTime end,
                                               Long excludeScheduleId) {
        List<String> details = new ArrayList<>();
        int venueHit = scheduleMapper.countVenueOverlap(venueId, start, end, excludeScheduleId);
        if (venueHit > 0) {
            return ConflictCheckVO.builder()
                    .pass(false).hitRule(R1)
                    .message("该场地在所选时间窗内已有课程安排")
                    .details(List.of("冲突时段数：" + venueHit))
                    .build();
        }
        int coachHit = scheduleMapper.countCoachOverlap(coachId, start, end, excludeScheduleId);
        if (coachHit > 0) {
            return ConflictCheckVO.builder()
                    .pass(false).hitRule(R2)
                    .message("该教练在所选时间窗内已有其他课程")
                    .details(List.of("冲突时段数：" + coachHit))
                    .build();
        }
        return ConflictCheckVO.builder().pass(true).message("校验通过").details(details).build();
    }

    /**
     * 预约期校验：完整跑一遍 R4→R7（R1/R2 在时段配置时已保证，此处仅做兜底）
     */
    public ConflictCheckVO checkBooking(CourseSchedule s, Long memberId) {
        List<String> details = new ArrayList<>();

        // R5-A 时段未开放（3001）
        if (s.getStatus() == null || s.getStatus() != 1) {
            return fail(R5A, "该时段未开放预约", details);
        }
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        java.time.LocalDateTime deadline = s.getBookingDeadline() != null
                ? s.getBookingDeadline()
                : s.getStartTime().minusMinutes(props.getBooking().getDeadlineBeforeStartMinutes());
        // R5-B 超过预约截止时间（3003）
        if (now.isAfter(deadline)) {
            return fail(R5, "已超过预约截止时间（" + deadline + "）", details);
        }

        // R7 重复预约
        Long dup = bookingMapper.selectCount(new LambdaQueryWrapper<Booking>()
                .eq(Booking::getScheduleId, s.getScheduleId())
                .eq(Booking::getMemberId, memberId)
                .in(Booking::getStatus, "PENDING", "CONFIRMED", "FINISHED"));
        if (dup != null && dup > 0) {
            return fail(R7, "您已预约该时段，请勿重复提交", details);
        }

        // R4 名额
        if (s.getBookedCount() >= s.getCapacity()) {
            return fail(R4, "该时段名额已满（" + s.getBookedCount() + "/" + s.getCapacity() + "）", details);
        }

        // R1 场地兜底校验
        int venueHit = scheduleMapper.countVenueOverlap(s.getVenueId(), s.getStartTime(),
                s.getEndTime(), s.getScheduleId());
        if (venueHit > 0) {
            return fail(R1, "场地在该时段存在冲突安排，请选择其他时段", details);
        }

        // R2 教练兜底校验
        int coachHit = scheduleMapper.countCoachOverlap(s.getCoachId(), s.getStartTime(),
                s.getEndTime(), s.getScheduleId());
        if (coachHit > 0) {
            return fail(R2, "教练在该时段存在课程冲突，请选择其他时段", details);
        }

        // R3 会员时间冲突
        int memberHit = bookingMapper.countMemberOverlap(memberId, s.getStartTime(), s.getEndTime());
        if (memberHit > 0) {
            return fail(R3, "您在同一时间段已有其他预约，请先取消或选择其他时段", details);
        }

        // R6 每日预约上限
        int daily = bookingMapper.countDailyBooked(memberId, s.getStartTime().toLocalDate().format(DAY));
        int limit = props.getBooking().getDailyLimit();
        if (daily >= limit) {
            return fail(R6, "已达到每日预约上限（" + limit + " 次）", details);
        }

        // 取消频次限制（运营策略，非硬性冲突，作为附加规则）
        int weeklyCancel = bookingMapper.countWeeklyCancelled(memberId);
        if (weeklyCancel >= props.getBooking().getWeeklyCancelLimit()) {
            return fail(R8, "本周取消次数已达上限（" + props.getBooking().getWeeklyCancelLimit() + " 次），暂时无法预约", details);
        }

        details.add("名额剩余 " + (s.getCapacity() - s.getBookedCount()) + " 个");
        return ConflictCheckVO.builder().pass(true).message("校验通过，可以提交预约").details(details).build();
    }

    /** 预检（不落库，供前端在点击「预约」前调用，提升交互体验） */
    public ConflictCheckVO preCheck(Long scheduleId, Long memberId) {
        CourseSchedule s = scheduleMapper.selectById(scheduleId);
        if (s == null) {
            return fail("R0", "时段不存在或已下架", new ArrayList<>());
        }
        return checkBooking(s, memberId);
    }

    private ConflictCheckVO fail(String rule, String message, List<String> details) {
        return ConflictCheckVO.builder().pass(false).hitRule(rule).message(message).details(details).build();
    }

    /** 判断预约是否占用名额（供取消/驳回时释放名额使用） */
    public boolean occupiesCapacity(String status) {
        try {
            return BookingStatus.of(status).occupiesCapacity();
        } catch (Exception e) {
            return false;
        }
    }

    public static String today() {
        return LocalDate.now().format(DAY);
    }
}
