package com.jsu.gym.common.security;

import lombok.Data;

import java.io.Serializable;
import java.util.HashSet;
import java.util.Set;

/**
 * 登录用户上下文对象（由 JWT 解析得到）
 */
@Data
public class LoginUser implements Serializable {

    private Long userId;
    private String username;
    private String realName;
    private String userType;
    /** 角色编码集合，如 MEMBER / COACH */
    private Set<String> roles = new HashSet<>();
    /** 权限编码集合，如 booking:audit */
    private Set<String> permissions = new HashSet<>();

    public boolean hasRole(String roleCode) {
        return roles.contains(roleCode);
    }

    public boolean hasPermission(String permCode) {
        if (roles.contains("SYS_ADMIN")) {
            return true;
        }
        return permissions.contains(permCode);
    }
}
