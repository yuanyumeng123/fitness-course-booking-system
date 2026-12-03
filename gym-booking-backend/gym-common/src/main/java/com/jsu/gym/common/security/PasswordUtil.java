package com.jsu.gym.common.security;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * 密码加密工具：BCrypt 加盐哈希，不可逆存储
 */
public final class PasswordUtil {

    private static final BCryptPasswordEncoder ENCODER = new BCryptPasswordEncoder();

    private PasswordUtil() {
    }

    public static String encode(String raw) {
        return ENCODER.encode(raw);
    }

    public static boolean matches(String raw, String encoded) {
        if (raw == null || encoded == null) {
            return false;
        }
        return ENCODER.matches(raw, encoded);
    }

    /** 用于生成初始化 SQL 中的密文 */
    /**
     * 口令强度校验：长度 8~32，且同时包含字母与数字。
     * 用于重置口令等管理操作，避免设置弱口令。
     */
    public static boolean isStrengthEnough(String raw) {
        if (raw == null) {
            return false;
        }
        int len = raw.length();
        if (len < 8 || len > 32) {
            return false;
        }
        boolean hasLetter = false;
        boolean hasDigit = false;
        for (char c : raw.toCharArray()) {
            if (Character.isLetter(c)) {
                hasLetter = true;
            } else if (Character.isDigit(c)) {
                hasDigit = true;
            }
        }
        return hasLetter && hasDigit;
    }

    public static void main(String[] args) {
        System.out.println(encode(args.length > 0 ? args[0] : "123456"));
    }
}
