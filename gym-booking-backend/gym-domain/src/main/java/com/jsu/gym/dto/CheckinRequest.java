package com.jsu.gym.dto;

import lombok.Data;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.io.Serializable;

/**
 * 签到/核销请求
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class CheckinRequest implements Serializable {

    @NotNull(message = "预约单不能为空")
    private Long bookingId;

    /** 核销/补签说明 */
    @Size(max = 200, message = "说明过长")
    private String remark;

}
