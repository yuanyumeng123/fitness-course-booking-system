package com.jsu.gym.dto;

import lombok.Data;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;

import java.io.Serializable;

/**
 * 推荐人工调整请求
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class RecommendFeedbackRequest implements Serializable {

    @NotNull(message = "推荐记录不能为空")
    private Long logId;

    /** ADOPT 采纳 / REJECT 不感兴趣 / ADJUST 调整排序 */
    @NotBlank(message = "反馈类型不能为空")
    private String feedback;

}
