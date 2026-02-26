package com.xiaoming.guard.annotation;

import java.lang.annotation.*;

/**
 * IP 黑名单注解
 * 拦截黑名单 IP 访问
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface IpBlacklist {
    
    /**
     * 黑名单 IP 列表
     */
    String[] value() default {};
    
    /**
     * 拒绝提示消息
     */
    String message() default "您的 IP 已被限制访问";
}
