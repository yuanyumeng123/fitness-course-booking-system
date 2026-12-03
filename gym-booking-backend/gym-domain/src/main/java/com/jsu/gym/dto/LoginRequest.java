package com.jsu.gym.dto;

import lombok.Data;

import jakarta.validation.constraints.NotBlank;

import java.io.Serializable;

/**
 * 登录请求
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class LoginRequest implements Serializable {

    @NotBlank(message = "账号不能为空")
    private String username;

    @NotBlank(message = "密码不能为空")
    private String password;

}
