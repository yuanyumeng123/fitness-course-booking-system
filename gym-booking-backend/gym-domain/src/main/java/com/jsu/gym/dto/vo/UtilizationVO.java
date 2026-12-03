package com.jsu.gym.dto.vo;

import lombok.Data;

import java.math.BigDecimal;

import java.io.Serializable;

/**
 * 利用率统计项
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class UtilizationVO implements Serializable {

    /** 维度：COURSE 课程 / COACH 教练 / VENUE 场地 */
    private String dimension;
    private Long targetId;
    private String targetName;
    private long scheduleCount;
    private long capacityTotal;
    private long bookedTotal;
    /** 利用率 = 已预约 / 开放名额 */
    private BigDecimal utilization;
    /** 核销率 */
    private BigDecimal checkinRate;
    private BigDecimal avgScore;

}
