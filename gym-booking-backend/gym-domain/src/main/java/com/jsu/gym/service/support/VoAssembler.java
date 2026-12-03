package com.jsu.gym.service.support;

import com.jsu.gym.common.config.GymProperties;
import com.jsu.gym.dto.vo.BookingVO;
import com.jsu.gym.dto.vo.ScheduleVO;
import com.jsu.gym.entity.Booking;
import com.jsu.gym.entity.Course;
import com.jsu.gym.entity.CourseSchedule;
import com.jsu.gym.common.enums.BookingStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 实体 → 展示对象装配器，集中处理状态文案与按钮可用性判定
 */
@Component
@RequiredArgsConstructor
public class VoAssembler {

    private final GymProperties props;

    /** 时段状态文案 */
    public String scheduleStatusLabel(Integer status) {
        if (status == null) {
            return "未知";
        }
        switch (status) {
            case 1:
                return "开放预约";
            case 0:
                return "已关闭";
            case 2:
                return "已结束";
            default:
                return "未知";
        }
    }

    public String bookingStatusLabel(String status) {
        try {
            return BookingStatus.of(status).getLabel();
        } catch (Exception e) {
            return status;
        }
    }

    public String checkinTypeLabel(String type) {
        if (type == null) {
            return null;
        }
        switch (type) {
            case "SELF":
                return "自助签到";
            case "STAFF":
                return "教练核销";
            case "MAKEUP":
                return "人工补签";
            default:
                return type;
        }
    }

    public String checkinStatusLabel(String status) {
        if (status == null) {
            return null;
        }
        switch (status) {
            case "ON_TIME":
                return "准时";
            case "LATE":
                return "迟到";
            case "MAKEUP":
                return "补签";
            case "ABSENT":
                return "未到";
            default:
                return status;
        }
    }

    /**
     * 装配时段 VO，并给出「是否可预约 + 不可预约原因」，供前端直接渲染
     */
    public ScheduleVO toScheduleVO(CourseSchedule s, Course course,
                                   String coachName, String venueName) {
        ScheduleVO vo = new ScheduleVO();
        vo.setScheduleId(s.getScheduleId());
        vo.setCourseId(s.getCourseId());
        if (course != null) {
            vo.setCourseName(course.getCourseName());
            vo.setCategory(course.getCategory());
        }
        vo.setCoachId(s.getCoachId());
        vo.setCoachName(coachName);
        vo.setVenueId(s.getVenueId());
        vo.setVenueName(venueName);
        vo.setStartTime(s.getStartTime());
        vo.setEndTime(s.getEndTime());
        vo.setCapacity(s.getCapacity());
        vo.setBookedCount(s.getBookedCount());
        int remaining = Math.max(0, s.getCapacity() - s.getBookedCount());
        vo.setRemaining(remaining);
        vo.setBookingDeadline(s.getBookingDeadline());
        vo.setStatus(s.getStatus());
        vo.setStatusLabel(scheduleStatusLabel(s.getStatus()));
        vo.setRemark(s.getRemark());

        LocalDateTime now = LocalDateTime.now();
        String reason = null;
        if (s.getStatus() == null || s.getStatus() != 1) {
            reason = "该时段未开放预约";
        } else if (s.getBookingDeadline() != null && now.isAfter(s.getBookingDeadline())) {
            reason = "已超过预约截止时间";
        } else if (remaining <= 0) {
            reason = "名额已满";
        } else if (s.getEndTime() != null && now.isAfter(s.getEndTime())) {
            reason = "该时段已结束";
        }
        vo.setBookable(reason == null);
        vo.setUnbookableReason(reason);
        return vo;
    }

    /**
     * 装配预约 VO，并计算「可取消/可签到/可评价」按钮态
     */
    public BookingVO toBookingVO(Booking b, CourseSchedule s, Course course,
                                 String memberName, String coachName, String venueName) {
        BookingVO vo = new BookingVO();
        vo.setBookingId(b.getBookingId());
        vo.setBookingNo(b.getBookingNo());
        vo.setMemberId(b.getMemberId());
        vo.setMemberName(memberName);
        vo.setScheduleId(b.getScheduleId());
        vo.setCourseId(b.getCourseId());
        if (course != null) {
            vo.setCourseName(course.getCourseName());
            vo.setCategory(course.getCategory());
        }
        if (s != null) {
            vo.setCoachId(s.getCoachId());
            vo.setVenueId(s.getVenueId());
            vo.setStartTime(s.getStartTime());
            vo.setEndTime(s.getEndTime());
        }
        vo.setCoachName(coachName);
        vo.setVenueName(venueName);
        vo.setStatus(b.getStatus());
        vo.setStatusLabel(bookingStatusLabel(b.getStatus()));
        vo.setBookTime(b.getBookTime());
        vo.setAuditTime(b.getAuditTime());
        vo.setAuditRemark(b.getAuditRemark());
        vo.setCancelReason(b.getCancelReason());
        vo.setRemark(b.getRemark());

        BookingStatus st = BookingStatus.of(b.getStatus());
        LocalDateTime now = LocalDateTime.now();
        // 可取消：待审核/已确认 且 未开始
        boolean cancellable = (st == BookingStatus.PENDING || st == BookingStatus.CONFIRMED)
                && s != null && s.getStartTime() != null && now.isBefore(s.getStartTime());
        vo.setCancellable(cancellable);
        // 可签到：已确认 且在签到窗口内
        if (st == BookingStatus.CONFIRMED && s != null) {
            LocalDateTime open = s.getStartTime()
                    .minusMinutes(props.getCheckin().getWindowOpenBeforeMinutes());
            LocalDateTime close = s.getStartTime()
                    .plusMinutes(props.getCheckin().getWindowCloseAfterMinutes());
            vo.setCheckinable(!now.isBefore(open) && !now.isAfter(close));
        } else {
            vo.setCheckinable(false);
        }
        // 可评价：已完成
        vo.setEvaluable(st == BookingStatus.FINISHED);
        return vo;
    }
}
