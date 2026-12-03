package com.jsu.gym.dto;

import lombok.Data;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.time.LocalDate;

import java.io.Serializable;

/**
 * 时段配置请求
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class ScheduleSaveRequest implements Serializable {

    @NotNull(message = "课程不能为空")
    private Long courseId;

    @NotNull(message = "开始时间不能为空")
    private LocalDateTime startTime;

    @NotNull(message = "结束时间不能为空")
    private LocalDateTime endTime;

    /** 不填则默认取课程容量 */
    private Integer capacity;

    /** 不填则默认 开课前 30 分钟 */
    private LocalDateTime bookingDeadline;

    private Long venueId;
    private Long coachId;
    private String remark;

}
