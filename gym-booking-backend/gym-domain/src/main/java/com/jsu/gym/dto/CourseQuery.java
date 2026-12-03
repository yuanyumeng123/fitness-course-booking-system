package com.jsu.gym.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

import java.io.Serializable;

/**
 * 课程组合条件分页查询参数
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class CourseQuery implements Serializable {

    /** 关键词：课程名/编号/简介模糊匹配 */
    private String keyword;
    /** 分类：力量/瑜伽/搏击/有氧/拉伸 */
    private String category;
    /** 难度 1-3 */
    private Integer difficulty;
    /** 目标：减脂/增肌/塑形/康复/减压 */
    private String targetGoal;
    /** 教练 */
    private Long coachId;
    /** 最低评分 */
    private BigDecimal minRating;
    /** 可选：仅查询指定日期有开放时段的课程 */
    private LocalDate availableDate;

    private Integer pageNum = 1;
    private Integer pageSize = 10;
    /** 排序字段：hot_score / rating_avg / price / create_time */
    private String sortField = "hot_score";
    /** asc / desc */
    private String sortOrder = "desc";

}
