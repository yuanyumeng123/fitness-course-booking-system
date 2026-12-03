package com.jsu.gym.dto.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.time.LocalDate;

import java.io.Serializable;

/**
 * 评价对象
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class EvaluationVO implements Serializable {

    private Long evaluationId;
    private Long bookingId;
    private Long memberId;
    private String memberName;
    private Long courseId;
    private String courseName;
    private Long coachId;
    private String coachName;
    private Integer score;
    private Integer coachScore;
    private String content;
    private Boolean anonymous;
    private String replyContent;
    private LocalDateTime replyTime;
    private LocalDateTime createTime;

}
