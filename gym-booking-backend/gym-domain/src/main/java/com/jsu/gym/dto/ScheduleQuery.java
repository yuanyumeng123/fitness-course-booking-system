package com.jsu.gym.dto;

import lombok.Data;

import java.time.LocalDate;

import java.io.Serializable;

/**
 * 时段查询参数
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class ScheduleQuery implements Serializable {

    private Long courseId;
    private Long coachId;
    private Long venueId;
    /** 查询日期，不填为当天 */
    private LocalDate date;
    /** 起始日期（查范围时使用） */
    private LocalDate from;
    private LocalDate to;
    /** 只看可预约 */
    private Boolean onlyBookable = false;

    private Integer pageNum = 1;
    private Integer pageSize = 20;

}
