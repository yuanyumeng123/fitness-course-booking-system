package com.jsu.gym.dto.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalDate;

import java.io.Serializable;

/**
 * 推荐权重配置对象
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class WeightConfigVO implements Serializable {

    private Long configId;
    private String configName;
    private BigDecimal preference;
    private BigDecimal behavior;
    private BigDecimal time;
    private BigDecimal hot;
    private BigDecimal coach;
    private String version;
    private Boolean active;
    private String remark;
    private String operatorName;
    private LocalDateTime createTime;

}
