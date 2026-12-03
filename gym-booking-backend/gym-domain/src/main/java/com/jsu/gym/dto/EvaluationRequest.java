package com.jsu.gym.dto;

import lombok.Data;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Size;

import java.io.Serializable;

/**
 * 提交评价请求
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class EvaluationRequest implements Serializable {

    @NotNull(message = "预约单不能为空")
    private Long bookingId;

    @NotNull(message = "请给出课程评分")
    @Min(value = 1, message = "评分范围 1-5")
    @Max(value = 5, message = "评分范围 1-5")
    private Integer score;

    @Min(value = 1, message = "评分范围 1-5")
    @Max(value = 5, message = "评分范围 1-5")
    private Integer coachScore;

    @Size(max = 500, message = "评价内容过长")
    private String content;

    private Boolean anonymous = false;

}
