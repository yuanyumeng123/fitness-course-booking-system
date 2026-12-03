package com.jsu.gym.dto.vo;

import lombok.Data;

import java.math.BigDecimal;

import java.io.Serializable;

/**
 * 课程展示对象
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class CourseVO implements Serializable {

    private Long courseId;
    private String courseCode;
    private String courseName;
    private String category;
    private Integer difficulty;
    private String difficultyLabel;
    private Integer duration;
    private Integer calorie;
    private String targetGoal;
    private Long coachId;
    private String coachName;
    private Long venueId;
    private String venueName;
    private Integer capacity;
    private BigDecimal price;
    private String coverUrl;
    private String description;
    private BigDecimal ratingAvg;
    private Integer ratingCount;
    private Integer hotScore;
    private Integer status;
    /** 最近一次可预约时段，便于列表直达 */
    private ScheduleVO nextSchedule;

}
