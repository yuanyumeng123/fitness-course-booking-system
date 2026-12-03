package com.jsu.gym.common.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jsu.gym.common.CacheHelper;
import com.jsu.gym.common.RedisKeys;
import com.jsu.gym.common.Result;
import com.jsu.gym.common.ResultCode;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.HashSet;
import java.util.List;

/**
 * 登录态与权限拦截器
 * 1) 校验 JWT 并写入 UserContext
 * 2) 校验 @RequiresPerm 声明的权限编码
 */
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;
    private final ObjectMapper objectMapper;
    private final CacheHelper cacheHelper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        // 预检请求直接放行
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        if (!(handler instanceof HandlerMethod hm)) {
            return true;
        }

        String header = request.getHeader("Authorization");
        String token = null;
        if (header != null && header.startsWith("Bearer ")) {
            token = header.substring(7);
        }
        if (token == null || token.isEmpty()) {
            write(response, ResultCode.UNAUTHORIZED);
            return false;
        }

        LoginUser user = new LoginUser();
        try {
            Claims claims = jwtUtil.parse(token);
            user.setUserId(Long.valueOf(claims.getSubject()));
            user.setUsername(claims.get("username", String.class));
            user.setRealName(claims.get("realName", String.class));
            user.setUserType(claims.get("userType", String.class));
            List<String> roles = claims.get("roles", List.class);
            List<String> perms = claims.get("perms", List.class);
            if (roles != null) {
                user.setRoles(new HashSet<>(roles));
            }
            if (perms != null) {
                user.setPermissions(new HashSet<>(perms));
            }
        } catch (JwtException | IllegalArgumentException e) {
            write(response, ResultCode.TOKEN_INVALID);
            return false;
        }

        // 登录态白名单校验：Redis 中不存在当前 token 说明已登出/改密/被禁用/其他设备重新登录，
        // 立即拒绝（Redis 降级时跳过该校验，保证无 Redis 的演示环境仍可登录使用）
        if (cacheHelper.isAvailable()) {
            Object activeToken = cacheHelper.get(RedisKeys.loginToken(user.getUserId()));
            if (activeToken == null || !activeToken.equals(token)) {
                write(response, ResultCode.TOKEN_INVALID);
                return false;
            }
        }

        UserContext.set(user);

        // 权限校验
        RequiresPerm requiresPerm = hm.getMethodAnnotation(RequiresPerm.class);
        if (requiresPerm == null) {
            requiresPerm = hm.getBeanType().getAnnotation(RequiresPerm.class);
        }
        if (requiresPerm != null) {
            boolean allowed = false;
            for (String p : requiresPerm.value()) {
                if (user.hasPermission(p) || user.hasRole(p)) {
                    allowed = true;
                    break;
                }
            }
            if (!allowed) {
                write(response, ResultCode.FORBIDDEN);
                return false;
            }
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        UserContext.clear();
    }

    private void write(HttpServletResponse response, ResultCode rc) throws Exception {
        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(Result.fail(rc)));
    }
}
