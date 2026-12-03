package com.jsu.gym.dto;

import lombok.Data;

import java.time.LocalDate;

import java.io.Serializable;

/**
 * 预约组合查询参数
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class BookingQuery implements Serializable {

    private Long memberId;
    private Long coachId;
    private Long courseId;
    private Long scheduleId;
    /** 状态：PENDING/CONFIRMED/FINISHED/CANCELLED/REJECTED/NOSHOW，逗号分隔支持多选 */
    private String status;
    private LocalDate from;
    private LocalDate to;
    private String keyword;

    private Integer pageNum = 1;
    private Integer pageSize = 10;

}
