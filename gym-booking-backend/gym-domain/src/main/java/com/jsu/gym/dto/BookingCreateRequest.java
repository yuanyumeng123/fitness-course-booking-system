package com.jsu.gym.dto;

import lombok.Data;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.io.Serializable;

/**
 * 发起预约请求
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class BookingCreateRequest implements Serializable {

    @NotNull(message = "请选择预约时段")
    private Long scheduleId;

    @Size(max = 200, message = "备注过长")
    private String remark;

}
