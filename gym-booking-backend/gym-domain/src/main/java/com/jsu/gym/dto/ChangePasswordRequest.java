package com.jsu.gym.dto;

import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.io.Serializable;

/**
 * 修改密码请求
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class ChangePasswordRequest implements Serializable {

    @NotBlank(message = "原密码不能为空")
    private String oldPassword;

    @NotBlank(message = "新密码不能为空")
    @Size(min = 8, max = 32, message = "新密码长度需为 8-32 位")
    private String newPassword;

}
