package com.example.knowledge.aspect;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 审计日志注解：标注在 Controller 方法上，由 AuditAspect 自动记录操作日志。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Auditable {

    /** 操作类型，如 UPLOAD / DELETE / CHAT / LOGIN */
    String action();

    /** 资源类型，如 DOCUMENT / CHAT / USER */
    String resourceType() default "";

    /** 是否记录入参（敏感接口可关闭） */
    boolean logArgs() default true;

    /** 是否记录返回结果 */
    boolean logResult() default false;
}
