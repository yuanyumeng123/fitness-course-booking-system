package com.jsu.gym.dto;

import lombok.Data;

import java.time.LocalDate;

import java.io.Serializable;

/**
 * 签到记录查询参数
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class CheckinQuery implements Serializable {

    private Long memberId;
    private Long coachId;
    private Long scheduleId;
    /** ON_TIME/LATE/MAKEUP/ABSENT */
    private String status;
    private LocalDate from;
    private LocalDate to;

    private Integer pageNum = 1;
    private Integer pageSize = 10;

}
