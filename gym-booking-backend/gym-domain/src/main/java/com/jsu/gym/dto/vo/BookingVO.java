package com.jsu.gym.dto.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.time.LocalDate;

import java.io.Serializable;

/**
 * 预约单对象
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class BookingVO implements Serializable {

    private Long bookingId;
    private String bookingNo;
    private Long memberId;
    private String memberName;
    private Long scheduleId;
    private Long courseId;
    private String courseName;
    private String category;
    private Long coachId;
    private String coachName;
    private Long venueId;
    private String venueName;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String status;
    private String statusLabel;
    private LocalDateTime bookTime;
    private LocalDateTime auditTime;
    private String auditRemark;
    private String cancelReason;
    private String remark;
    /** 是否允许取消 */
    private Boolean cancellable;
    /** 是否允许签到 */
    private Boolean checkinable;
    /** 是否允许评价 */
    private Boolean evaluable;

}
