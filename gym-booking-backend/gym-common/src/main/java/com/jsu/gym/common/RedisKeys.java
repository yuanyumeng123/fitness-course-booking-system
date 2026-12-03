package com.jsu.gym.common;

/**
 * Redis Key 统一前缀（集中管理，避免散落魔法字符串）
 */
public final class RedisKeys {

    private RedisKeys() {
    }

    /** 登录令牌：login:token:{userId} */
    public static String loginToken(Long userId) {
        return "login:token:" + userId;
    }

    /** 有效权重配置缓存 */
    public static final String ACTIVE_WEIGHTS = "reco:weights:active";

    /** 登录失败计数：login:fail:{username}（连续失败达阈值后临时锁定，防范在线口令爆破） */
    public static String loginFail(String username) {
        return "login:fail:" + username;
    }
}
