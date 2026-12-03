package com.jsu.gym.dto.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.time.LocalDate;

import java.io.Serializable;

/**
 * 签到记录对象
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class CheckinVO implements Serializable {

    private Long checkinId;
    private Long bookingId;
    private String bookingNo;
    private Long memberId;
    private Long scheduleId;
    private String memberName;
    private Long courseId;
    private String courseName;
    private LocalDateTime checkinTime;
    private String checkinType;
    private String checkinTypeLabel;
    private String status;
    private String statusLabel;
    private String remark;

}
