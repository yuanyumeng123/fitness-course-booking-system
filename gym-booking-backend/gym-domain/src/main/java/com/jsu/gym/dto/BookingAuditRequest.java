package com.jsu.gym.dto;

import lombok.Data;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.io.Serializable;

/**
 * 预约审核请求
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class BookingAuditRequest implements Serializable {

    @NotNull(message = "预约单不能为空")
    private Long bookingId;

    @NotNull(message = "审核结论不能为空")
    private Boolean approved;

    @Size(max = 200, message = "审核意见过长")
    private String remark;

}
