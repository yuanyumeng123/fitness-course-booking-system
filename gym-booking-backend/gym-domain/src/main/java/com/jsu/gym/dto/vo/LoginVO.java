package com.jsu.gym.dto.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 登录响应
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class LoginVO implements Serializable {

    private String token;
    private long expiresIn;
    private UserVO user;

}
