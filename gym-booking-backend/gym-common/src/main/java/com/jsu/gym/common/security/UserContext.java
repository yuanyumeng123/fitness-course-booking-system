package com.jsu.gym.common.security;

import com.jsu.gym.common.BusinessException;
import com.jsu.gym.common.ResultCode;

/**
 * 基于 ThreadLocal 的登录态持有者（请求结束后由拦截器清理，防内存泄漏）
 */
public final class UserContext {

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(LoginUser user) {
        HOLDER.set(user);
    }

    public static LoginUser get() {
        return HOLDER.get();
    }

    /** 获取当前用户，未登录直接抛 2001 */
    public static LoginUser mustGet() {
        LoginUser u = HOLDER.get();
        if (u == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        return u;
    }

    public static Long userId() {
        return mustGet().getUserId();
    }

    public static void clear() {
        HOLDER.remove();
    }
}
