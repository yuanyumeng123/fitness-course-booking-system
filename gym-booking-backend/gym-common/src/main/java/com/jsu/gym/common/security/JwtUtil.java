package com.jsu.gym.common.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Date;
import java.util.List;

/**
 * JWT 工具：签发与校验（HS256）
 */
@Slf4j
@Component
public class JwtUtil {

    @Value("${gym.jwt.secret}")
    private String secret;

    @Value("${gym.jwt.expire-minutes}")
    private long expireMinutes;

    private volatile SecretKey generatedKey;

    /**
     * 启动即校验密钥长度：HS256 要求密钥至少 32 字节（256 位）。
     * 若留待运行期才失败，会导致所有需要鉴权的接口 500 且难以定位，故 fail-fast。
     */
    @PostConstruct
    public void checkSecret() {
        if (StringUtils.hasText(secret)
                && secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("配置的 gym.jwt.secret 长度不足 32 字节（HS256 要求至少 256 位），"
                    + "请通过环境变量 GYM_JWT_SECRET 配置更长的密钥后重启");
        }
        // 未配置密钥时在启动阶段一次性生成随机密钥：仓库不再保存明文密钥，避免被伪造任意用户令牌；
        // 代价是服务重启后已签发令牌全部失效（需重新登录），演示环境可接受。
        // 必须在此处初始化而非懒加载：懒加载在并发首次调用时可能各生成不同密钥，
        // 导致签发与校验密钥不一致，令牌校验时好时坏且难以定位
        if (!StringUtils.hasText(secret)) {
            byte[] bytes = new byte[32];
            new SecureRandom().nextBytes(bytes);
            generatedKey = Keys.hmacShaKeyFor(bytes);
            log.warn("未配置 gym.jwt.secret（环境变量 GYM_JWT_SECRET），已生成临时随机密钥，"
                    + "服务重启后所有登录将失效；生产环境务必显式配置");
        }
    }

    private SecretKey key() {
        if (StringUtils.hasText(secret)) {
            return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        }
        return generatedKey;
    }

    /** 签发令牌，携带用户 ID、账号、类型与权限摘要 */
    public String issue(LoginUser user) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .subject(String.valueOf(user.getUserId()))
                .claim("username", user.getUsername())
                .claim("realName", user.getRealName())
                .claim("userType", user.getUserType())
                .claim("roles", List.copyOf(user.getRoles()))
                .claim("perms", List.copyOf(user.getPermissions()))
                .issuedAt(new Date(now))
                .expiration(new Date(now + expireMinutes * 60_000L))
                .signWith(key())
                .compact();
    }

    /** 解析令牌，失败抛出 JwtException 由调用方处理 */
    public Claims parse(String token) throws JwtException {
        return Jwts.parser()
                .verifyWith(key())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public long getExpireMinutes() {
        return expireMinutes;
    }
}
