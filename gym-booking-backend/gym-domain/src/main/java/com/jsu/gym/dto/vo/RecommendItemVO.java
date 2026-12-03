package com.jsu.gym.dto.vo;

import lombok.Data;

import java.util.List;
import java.math.BigDecimal;

import java.io.Serializable;

/**
 * 推荐结果项（含推荐依据，支持人工调整）
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class RecommendItemVO implements Serializable {

    private Long courseId;
    private String courseName;
    private String category;
    private Integer difficulty;
    private Integer duration;
    private Integer calorie;
    private String targetGoal;
    private String coachName;
    private BigDecimal ratingAvg;
    private Integer hotScore;
    /** 综合推荐分 */
    private BigDecimal score;
    /** 五因素得分明细 */
    private BigDecimal fPreference;
    private BigDecimal fBehavior;
    private BigDecimal fTime;
    private BigDecimal fHot;
    private BigDecimal fCoach;
    /** 推荐依据文案，如「您偏好 瑜伽，该课程匹配度高」 */
    private List<String> reasons;
    /** 推荐记录 ID（用于人工调整回执） */
    private Long logId;
    /** 可预约时段 */
    private List<ScheduleVO> schedules;
    /** 是否已被人工调整 */
    private Boolean adjusted;

}
