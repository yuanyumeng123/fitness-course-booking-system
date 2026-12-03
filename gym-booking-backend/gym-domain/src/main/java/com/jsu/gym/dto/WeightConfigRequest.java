package com.jsu.gym.dto;

import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

import java.io.Serializable;

/**
 * 推荐权重配置请求（版本化保留历史）
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class WeightConfigRequest implements Serializable {

    @NotBlank(message = "配置名称不能为空")
    private String configName;

    @NotNull(message = "偏好匹配权重不能为空")
    private BigDecimal preference;

    @NotNull(message = "行为相似权重不能为空")
    private BigDecimal behavior;

    @NotNull(message = "时间吻合权重不能为空")
    private BigDecimal time;

    @NotNull(message = "课程热度权重不能为空")
    private BigDecimal hot;

    @NotNull(message = "教练评分权重不能为空")
    private BigDecimal coach;

    private String remark;

    /** true 表示保存后立即生效 */
    private Boolean activate = false;

}
