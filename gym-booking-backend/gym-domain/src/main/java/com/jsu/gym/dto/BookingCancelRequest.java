package com.jsu.gym.dto;

import lombok.Data;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.io.Serializable;

/**
 * 取消预约请求
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class BookingCancelRequest implements Serializable {

    @NotNull(message = "预约单不能为空")
    private Long bookingId;

    @Size(max = 200, message = "取消原因过长")
    private String reason;

}
