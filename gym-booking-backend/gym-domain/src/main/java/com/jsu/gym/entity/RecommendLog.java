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
 * 推荐记录表（表 recommend_log）
 *
 * @author 龙泽浩 2023400755
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("recommend_log")
public class RecommendLog {

    @TableId(value = "log_id", type = IdType.AUTO)
    private Long logId;
    private Long memberId;
    private Long courseId;
    private Long scheduleId;
    private BigDecimal score;
    @TableField("f_preference")
    private BigDecimal preference;
    @TableField("f_behavior")
    private BigDecimal behavior;
    @TableField("f_time")
    private BigDecimal time;
    @TableField("f_hot")
    private BigDecimal hot;
    @TableField("f_coach")
    private BigDecimal coach;
    private String reason;
    private String algorithmVersion;
    private Integer adjusted;
    private String feedback;
    private LocalDateTime recommendTime;

}
