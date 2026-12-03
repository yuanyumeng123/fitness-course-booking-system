package com.jsu.gym.common.log;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jsu.gym.common.security.LoginUser;
import com.jsu.gym.common.security.UserContext;
import com.jsu.gym.entity.SysOperationLog;
import com.jsu.gym.mapper.SysOperationLogMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 操作日志切面：记录谁在什么时间对哪个模块做了什么，结果如何，耗时多久
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class OperationLogAspect {

    private final SysOperationLogMapper operationLogMapper;
    private final ObjectMapper objectMapper;

    @Around("@annotation(operationLog)")
    public Object around(ProceedingJoinPoint pjp, OperationLog operationLog) throws Throwable {
        long start = System.currentTimeMillis();
        String status = "SUCCESS";
        String errorMsg = null;
        Object result;
        try {
            result = pjp.proceed();
            return result;
        } catch (Throwable t) {
            status = "FAIL";
            errorMsg = truncate(t.getMessage(), 480);
            throw t;
        } finally {
            try {
                saveLog(pjp, operationLog, status, errorMsg, System.currentTimeMillis() - start);
            } catch (Exception e) {
                log.warn("操作日志写入失败: {}", e.getMessage());
            }
        }
    }

    /**
     * 注意：此方法必须同步执行。切面自调用 @Async 不会经过代理（注解无效），
     * 且异步线程中 ThreadLocal（UserContext/RequestContextHolder）已清理，取不到用户与请求信息。
     */
    protected void saveLog(ProceedingJoinPoint pjp, OperationLog ann, String status,
                           String errorMsg, long cost) {
        SysOperationLog entity = new SysOperationLog();
        LoginUser user = UserContext.get();
        if (user != null) {
            entity.setUserId(user.getUserId());
            entity.setUsername(user.getUsername());
        }
        entity.setModule(ann.module());
        entity.setOperation(ann.operation());
        entity.setResultStatus(status);
        entity.setErrorMsg(errorMsg);
        entity.setCostMs(cost);

        ServletRequestAttributes attrs =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs != null) {
            HttpServletRequest req = attrs.getRequest();
            entity.setMethod(req.getMethod());
            entity.setRequestUri(truncate(req.getRequestURI(), 250));
            entity.setIp(clientIp(req));
            if (ann.saveParam()) {
                entity.setRequestParam(truncate(serializeArgs(pjp.getArgs()), 950));
            }
        }
        operationLogMapper.insert(entity);
    }

    /** 序列化入参，跳过无法序列化的类型 */
    private String serializeArgs(Object[] args) {
        if (args == null || args.length == 0) {
            return null;
        }
        List<Object> list = Arrays.stream(args)
                .filter(a -> !(a instanceof MultipartFile)
                        && !(a instanceof HttpServletRequest))
                .collect(Collectors.toList());
        try {
            return objectMapper.writeValueAsString(list);
        } catch (Exception e) {
            return list.toString();
        }
    }

    private String clientIp(HttpServletRequest req) {
        String[] headers = {"X-Forwarded-For", "X-Real-IP", "Proxy-Client-IP"};
        for (String h : headers) {
            String v = req.getHeader(h);
            if (v != null && !v.isBlank() && !"unknown".equalsIgnoreCase(v)) {
                return v.split(",")[0].trim();
            }
        }
        return req.getRemoteAddr();
    }

    private String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max);
    }
}
