package com.jsu.gym.dto.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.time.LocalDate;

import java.io.Serializable;

/**
 * 课程开放时段对象
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class ScheduleVO implements Serializable {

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
    private Integer capacity;
    private Integer bookedCount;
    private Integer remaining;
    private LocalDateTime bookingDeadline;
    private Integer status;
    private String statusLabel;
    /** 备注（供编辑时段时回显，避免保存后被意外清空） */
    private String remark;
    /** 是否开放预约（供前端按钮态） */
    private Boolean bookable;
    /** 不可预约原因（可解释性） */
    private String unbookableReason;

}
