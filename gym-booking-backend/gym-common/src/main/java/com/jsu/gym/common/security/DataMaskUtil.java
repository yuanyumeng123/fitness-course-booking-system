package com.jsu.gym.common.security;

/**
 * 敏感数据脱敏工具：按最小必要原则对外输出手机号等字段
 */
public final class DataMaskUtil {

    private DataMaskUtil() {
    }

    public static String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    public static String maskName(String name) {
        if (name == null || name.length() <= 1) {
            return name;
        }
        return name.charAt(0) + "*".repeat(name.length() - 1);
    }
}
