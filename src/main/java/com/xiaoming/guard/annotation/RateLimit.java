package com.xiaoming.guard.annotation;

import java.lang.annotation.*;
import java.util.concurrent.TimeUnit;

/**
 * 限流注解
 * 支持滑动窗口和令牌桶两种算法，可按 IP、用户、接口等多种维度限流
 * 支持在同一个方法上重复标注实现多维度限流
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Repeatable(RateLimit.RateLimits.class)
public @interface RateLimit {
    
    /**
     * 限流注解容器（用于支持重复标注）
     */
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @Documented
    @interface RateLimits {
        RateLimit[] value();
    }
    
    /**
     * 限流维度
     */
    LimitType limitType() default LimitType.DEFAULT;
    
    /**
     * 限流算法
     */
    Algorithm algorithm() default Algorithm.TOKEN_BUCKET;
    
    /**
     * 每秒/每窗口允许通过的请求数
     * 滑动窗口：窗口内请求数限制
     * 令牌桶：每秒补充的令牌数
     */
    double qps() default 100;
    
    /**
     * 窗口大小（配合 windowUnit 使用）
     * 滑动窗口：窗口时间跨度
     * 令牌桶：补充周期
     */
    long window() default 1;
    
    /**
     * 时间单位
     */
    TimeUnit windowUnit() default TimeUnit.SECONDS;
    
    /**
     * 令牌桶容量（仅令牌桶算法有效）
     * 默认 0 表示使用 qps 值
     */
    long capacity() default 0;
    
    /**
     * 限流等待时间（秒），超过则拒绝
     */
    long timeout() default 0;
    
    /**
     * 限流提示消息
     */
    String message() default "系统繁忙，请稍后再试";
    
    /**
     * 限流维度
     */
    enum LimitType {
        /**
         * 默认全局限流
         */
        DEFAULT,
        
        /**
         * 按 IP 限流
         */
        IP,
        
        /**
         * 按用户限流（需登录）
         */
        USER,
        
        /**
         * 按接口路径限流
         */
        API,
        
        /**
         * 自定义 key
         */
        CUSTOM
    }
    
    /**
     * 限流算法
     */
    enum Algorithm {
        /**
         * 令牌桶 - 允许突发流量，较均衡
         */
        TOKEN_BUCKET,
        
        /**
         * 滑动窗口 - 更精确，不允许突发
         */
        SLIDING_WINDOW
    }
}
