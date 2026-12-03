package com.jsu.gym.dto.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 角色与权限视图对象（用于展示 RBAC 权限矩阵）
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class RoleVO implements Serializable {

    private Long roleId;
    private String roleCode;
    private String roleName;
    private String description;
    private Integer status;
    /** 该角色拥有的权限编码 */
    private List<String> permissions;
    /** 该角色拥有的权限名称 */
    private List<String> permissionNames;
    /** 持有该角色的用户数 */
    private Integer userCount;
}
