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
 * 推荐权重配置表（表 recommend_weight_config）
 *
 * @author 龙泽浩 2023400755
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("recommend_weight_config")
public class RecommendWeightConfig {

    @TableId(value = "config_id", type = IdType.AUTO)
    private Long configId;
    private String configName;
    @TableField("w_preference")
    private BigDecimal preference;
    @TableField("w_behavior")
    private BigDecimal behavior;
    @TableField("w_time")
    private BigDecimal time;
    @TableField("w_hot")
    private BigDecimal hot;
    @TableField("w_coach")
    private BigDecimal coach;
    private String version;
    @TableField("is_active")
    private Integer active;
    private Long operatorId;
    private String remark;
    private LocalDateTime createTime;

}
