package com.example.knowledge.tenant;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 租户拦截器。
 *
 * 与 JwtAuthenticationFilter 协作：
 *   - 若 JWT 过滤器已写入 TenantContext，则直接复用（生产路径）
 *   - 否则从 X-Tenant-ID / X-User-ID Header 兜底（测试/调试路径）
 *
 * 在 afterCompletion 中统一清理 ThreadLocal，防止内存泄漏。
 */
@Slf4j
@Component
public class TenantInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // JWT 过滤器已设置则跳过
        if (TenantContext.getTenantId() != null) {
            return true;
        }

        String tenantId = request.getHeader("X-Tenant-ID");
        String userIdStr = request.getHeader("X-User-ID");
        String deptIdStr = request.getHeader("X-Department-ID");

        if (!StringUtils.hasText(tenantId)) {
            tenantId = "default";
            log.debug("未提供 X-Tenant-ID，使用默认租户");
        }

        TenantContext.setTenantId(tenantId);

        if (StringUtils.hasText(userIdStr)) {
            try {
                TenantContext.setUserId(Long.valueOf(userIdStr));
            } catch (NumberFormatException ignored) {
            }
        }

        if (StringUtils.hasText(deptIdStr)) {
            try {
                TenantContext.setDepartmentId(Long.valueOf(deptIdStr));
            } catch (NumberFormatException ignored) {
            }
        }

        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        // 统一清理 ThreadLocal（JWT 和 Header 两条路径都覆盖）
        TenantContext.clear();
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }
}
