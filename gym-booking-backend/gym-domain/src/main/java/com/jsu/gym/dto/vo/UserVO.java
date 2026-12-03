package com.jsu.gym.dto.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户与角色视图对象（脱敏：仅返回掩码手机号，不暴露口令）
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class UserVO implements Serializable {

    private Long userId;
    private String username;
    private String realName;
    /** 掩码手机号，如 138****0001 */
    private String maskedPhone;
    private String userType;
    private String userTypeLabel;
    private Integer status;
    private String statusLabel;
    private LocalDateTime lastLogin;
    private LocalDateTime createTime;
    /** 已分配角色编码 */
    private List<String> roles;
    /** 角色名称（中文，便于展示） */
    private List<String> roleNames;
    /** 该用户经由角色获得的权限编码 */
    private List<String> permissions;
}
