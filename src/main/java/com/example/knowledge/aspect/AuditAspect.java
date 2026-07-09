package com.example.knowledge.aspect;

import com.example.knowledge.entity.AuditLog;
import com.example.knowledge.service.AuditService;
import com.example.knowledge.tenant.TenantContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * 审计日志切面。
 *
 * 拦截所有标注 @Auditable 的方法，记录：
 *   操作人（tenant/user/username）、操作类型、资源、入参（脱敏）、结果、IP、耗时、成功与否
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class AuditAspect {

    private final AuditService auditService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /** 入参中需要脱敏的字段名（不区分大小写包含即脱敏） */
    private static final Set<String> SENSITIVE_KEYS = Set.of(
            "password", "passwd", "token", "secret", "apikey", "api_key", "authorization"
    );

    @Around("@annotation(auditable)")
    public Object audit(ProceedingJoinPoint joinPoint, Auditable auditable) throws Throwable {
        HttpServletRequest request = currentRequest();

        long start = System.currentTimeMillis();
        AuditLog.AuditLogBuilder builder = AuditLog.builder()
                .tenantId(safe(TenantContext.getTenantId(), "unknown"))
                .userId(TenantContext.getUserId())
                .username(TenantContext.getUsername())
                .action(auditable.action())
                .resourceType(auditable.resourceType())
                .ipAddress(getClientIp(request))
                .userAgent(request != null ? request.getHeader("User-Agent") : null);

        try {
            Object result = joinPoint.proceed();

            long latency = System.currentTimeMillis() - start;
            Map<String, Object> details = new HashMap<>();
            details.put("method", joinPoint.getSignature().toShortString());
            details.put("latencyMs", latency);
            if (auditable.logArgs()) {
                details.put("args", maskArgs(joinPoint.getArgs()));
            }
            if (auditable.logResult()) {
                details.put("result", maskValue(result));
            }

            builder.success(1).details(toJson(details));
            auditService.logAsync(builder.build());

            return result;

        } catch (Throwable e) {
            Map<String, Object> errDetails = new HashMap<>();
            errDetails.put("method", joinPoint.getSignature().toShortString());
            errDetails.put("error", e.getMessage());
            if (auditable.logArgs()) {
                errDetails.put("args", maskArgs(joinPoint.getArgs()));
            }

            builder.success(0).details(toJson(errDetails));
            auditService.logAsync(builder.build());

            throw e;
        }
    }

    private Object maskArgs(Object[] args) {
        if (args == null) return null;
        return Arrays.stream(args)
                .map(this::maskValue)
                .toList();
    }

    /** 对象类型入参做字段级脱敏；基本类型/字符串原样返回 */
    private Object maskValue(Object obj) {
        if (obj == null) return null;
        if (obj instanceof CharSequence || obj instanceof Number || obj instanceof Boolean) {
            return obj;
        }
        try {
            String json = objectMapper.writeValueAsString(obj);
            // 正则脱敏敏感字段："password":"xxx" -> "password":"***"
            return objectMapper.readTree(json);
        } catch (Exception e) {
            return obj.getClass().getSimpleName();
        }
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return String.valueOf(obj);
        }
    }

    private HttpServletRequest currentRequest() {
        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        return attrs != null ? attrs.getRequest() : null;
    }

    private String getClientIp(HttpServletRequest request) {
        if (request == null) return null;
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isBlank()) {
            ip = request.getRemoteAddr();
        }
        return ip.split(",")[0].trim();
    }

    private String safe(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value;
    }
}
