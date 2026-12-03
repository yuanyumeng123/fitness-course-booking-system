package com.jsu.gym.common.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 密码加密工具单元测试（安全相关）
 */
@DisplayName("密码加密工具")
class PasswordUtilTest {

    @Test
    @DisplayName("BCrypt 加密后可校验通过")
    void shouldMatchAfterEncode() {
        String encoded = PasswordUtil.encode("123456");
        assertTrue(PasswordUtil.matches("123456", encoded));
    }

    @Test
    @DisplayName("同一明文两次加密结果不同（加盐）")
    void shouldUseSalt() {
        assertNotEquals(PasswordUtil.encode("123456"), PasswordUtil.encode("123456"));
    }

    @Test
    @DisplayName("错误密码校验失败")
    void shouldRejectWrongPassword() {
        assertFalse(PasswordUtil.matches("wrong", PasswordUtil.encode("123456")));
    }

    @Test
    @DisplayName("空值安全：不抛异常并返回 false")
    void shouldHandleNull() {
        assertFalse(PasswordUtil.matches(null, "x"));
        assertFalse(PasswordUtil.matches("x", null));
    }

    @Test
    @DisplayName("手机号脱敏保留前后段")
    void shouldMaskPhone() {
        assertEquals("138****0001", DataMaskUtil.maskPhone("13800000001"));
        assertEquals("138****0001", DataMaskUtil.maskPhone("138****0001"));
        assertNull(DataMaskUtil.maskPhone(null));
    }
}
