package com.jsu.gym.dto.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.time.LocalDate;

import java.io.Serializable;

/**
 * 学习记录对象
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class LearningRecordVO implements Serializable {

    private Long recordId;
    private Long bookingId;
    private Long memberId;
    private String memberName;
    private Long courseId;
    private String courseName;
    private Integer actualDuration;
    private Integer calorieBurn;
    private Integer intensity;
    private String notes;
    private String coachComment;
    private LocalDateTime completeTime;

}
