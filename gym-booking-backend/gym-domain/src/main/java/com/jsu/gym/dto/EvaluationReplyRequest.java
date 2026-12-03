package com.jsu.gym.dto;

import lombok.Data;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.io.Serializable;

/**
 * 教练回复评价请求
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class EvaluationReplyRequest implements Serializable {

    @NotNull(message = "评价不能为空")
    private Long evaluationId;

    @NotBlank(message = "回复内容不能为空")
    @Size(max = 500, message = "回复内容过长")
    private String content;

}
