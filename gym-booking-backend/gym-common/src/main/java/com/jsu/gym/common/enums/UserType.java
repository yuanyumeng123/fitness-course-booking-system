package com.jsu.gym.common.enums;

import lombok.Getter;

/**
 * 用户类型（与 sys_role.role_code 对齐，便于权限判定）
 */
@Getter
public enum UserType {

    MEMBER("会员"),
    COACH("教练"),
    TEACH_ADMIN("教学管理人员"),
    SYS_ADMIN("系统管理员");

    private final String label;

    UserType(String label) {
        this.label = label;
    }

    public boolean isAdmin() {
        return this == TEACH_ADMIN || this == SYS_ADMIN;
    }

    /** 编码 → 中文名称；编码非法时原样返回，避免展示层抛异常 */
    public static String labelOf(String code) {
        if (code == null || code.isBlank()) {
            return "";
        }
        for (UserType t : values()) {
            if (t.name().equals(code)) {
                return t.label;
            }
        }
        return code;
    }
}
