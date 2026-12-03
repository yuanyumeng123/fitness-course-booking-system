package com.jsu.gym.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;
import java.math.BigDecimal;

/**
 * 课程表（表 course）
 *
 * @author 龙泽浩 2023400755
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("course")
public class Course {

    @TableId(value = "course_id", type = IdType.AUTO)
    private Long courseId;
    private String courseCode;
    private String courseName;
    private String category;
    private Integer difficulty;
    private Integer duration;
    private Integer calorie;
    private String targetGoal;
    private Long coachId;
    private Long venueId;
    private Integer capacity;
    private BigDecimal price;
    private String coverUrl;
    private String description;
    private BigDecimal ratingAvg;
    private Integer ratingCount;
    private Integer hotScore;
    private Integer status;
    @TableLogic
    private Integer deleted;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

}
