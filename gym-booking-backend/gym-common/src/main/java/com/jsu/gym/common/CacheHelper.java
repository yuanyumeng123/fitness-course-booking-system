package com.jsu.gym.common;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 缓存助手：对 Redis 操作做降级保护
 *
 * 设计考量：毕设演示环境不一定部署 Redis，缓存属于「加速手段」而非「功能前提」，
 * 因此所有缓存读写失败都不应影响主流程，只记录告警并继续执行。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CacheHelper {

    private final RedisTemplate<String, Object> redisTemplate;

    private volatile boolean available = true;

    public void set(String key, Object value, Duration ttl) {
        if (!available) {
            return;
        }
        try {
            if (ttl == null) {
                redisTemplate.opsForValue().set(key, value);
            } else {
                redisTemplate.opsForValue().set(key, value, ttl);
            }
        } catch (Exception e) {
            degrade("写入", key, e);
        }
    }

    public Object get(String key) {
        if (!available) {
            return null;
        }
        try {
            return redisTemplate.opsForValue().get(key);
        } catch (Exception e) {
            degrade("读取", key, e);
            return null;
        }
    }

    public void delete(String key) {
        if (!available) {
            return;
        }
        try {
            redisTemplate.delete(key);
        } catch (Exception e) {
            degrade("删除", key, e);
        }
    }

    /**
     * 原子自增计数（用于登录失败计数等场景），首次自增时设置过期时间。
     * Redis 不可用（降级）时返回 -1，调用方据此跳过计数逻辑，保证主流程可用。
     */
    public long increment(String key, Duration ttl) {
        if (!available) {
            return -1;
        }
        try {
            Long v = redisTemplate.opsForValue().increment(key);
            if (v == null) {
                return -1;
            }
            if (v == 1L && ttl != null) {
                redisTemplate.expire(key, ttl);
            }
            return v;
        } catch (Exception e) {
            degrade("自增", key, e);
            return -1;
        }
    }

    /** Redis 是否处于可用状态（降级后返回 false，供拦截器决定是否跳过登录态校验） */
    public boolean isAvailable() {
        return available;
    }

    /** 首次失败即标记不可用，避免每次请求都等待连接超时，保证接口响应时间 */
    private void degrade(String action, String key, Exception e) {
        available = false;
        log.warn("Redis {} 失败，已降级为直连数据库模式（key={}, cause={}）", action, key, e.getMessage());
    }

    /**
     * 降级自愈探测：每 60 秒尝试一次 PING，恢复后自动切回缓存模式，
     * 避免一次抖动导致整个服务生命周期内 Redis 永久不可用
     */
    @Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
    public void probe() {
        if (available) {
            return;
        }
        try {
            redisTemplate.getConnectionFactory().getConnection().ping();
            available = true;
            log.info("Redis 探测成功，已恢复缓存模式");
        } catch (Exception ignore) {
            // Redis 尚未恢复，保持降级，等待下轮探测
        }
    }
}
