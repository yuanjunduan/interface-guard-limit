package com.xiaoming.guard.annotation;

import java.lang.annotation.*;

/**
 * IP 白名单注解
 * 只允许白名单 IP 访问
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface IpWhitelist {
    
    /**
     * 白名单 IP 列表
     */
    String[] value() default {};
    
    /**
     * 拒绝提示消息
     */
    String message() default "您的 IP 不在允许访问列表中";
}
