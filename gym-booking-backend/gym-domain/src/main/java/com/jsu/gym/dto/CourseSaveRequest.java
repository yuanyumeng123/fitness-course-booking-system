package com.jsu.gym.dto;

import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

import java.io.Serializable;

/**
 * 课程新增/修改请求
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class CourseSaveRequest implements Serializable {

    @NotBlank(message = "课程名称不能为空")
    @Size(max = 80, message = "课程名称过长")
    private String courseName;

    @NotBlank(message = "课程分类不能为空")
    private String category;

    @NotNull(message = "难度不能为空")
    @Min(value = 1, message = "难度取值 1-3")
    @Max(value = 3, message = "难度取值 1-3")
    private Integer difficulty;

    @NotNull(message = "时长不能为空")
    @Min(value = 10, message = "时长至少 10 分钟")
    private Integer duration;

    private Integer calorie;
    private String targetGoal;

    @NotNull(message = "授课教练不能为空")
    private Long coachId;

    @NotNull(message = "默认场地不能为空")
    private Long venueId;

    @NotNull(message = "容量不能为空")
    @Min(value = 1, message = "容量至少 1 人")
    private Integer capacity;

    private BigDecimal price;
    private String coverUrl;

    @Size(max = 500, message = "课程简介过长")
    private String description;

}
