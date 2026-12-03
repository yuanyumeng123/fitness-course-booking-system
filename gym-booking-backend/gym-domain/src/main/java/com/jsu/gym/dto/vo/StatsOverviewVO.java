package com.jsu.gym.dto.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

import java.io.Serializable;

/**
 * 统计概览看板数据
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class StatsOverviewVO implements Serializable {

    private long memberCount;
    private long coachCount;
    private long courseCount;
    private long scheduleCount;
    private long bookingTotal;
    private long bookingPending;
    private long bookingConfirmed;
    private long bookingFinished;
    private long bookingCancelled;
    /** 整体核销率 = 已签到 / 已确认 */
    private BigDecimal checkinRate;
    /** 平均评分 */
    private BigDecimal avgScore;
    /** 场地时段利用率 */
    private List<UtilizationVO> topUtilization;

}
