package com.xiaoming.guard.annotation;

import java.lang.annotation.*;
import java.util.concurrent.TimeUnit;

/**
 * 熔断注解
 * 当失败率达到阈值时自动熔断，保护系统
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface CircuitBreaker {
    
    /**
     * 熔断名称（唯一标识）
     */
    String name() default "";
    
    /**
     * 失败率阈值（百分比，如 50 表示 50%）
     */
    int failureRateThreshold() default 50;
    
    /**
     * 慢调用率阈值（百分比）
     */
    int slowCallRateThreshold() default 100;
    
    /**
     * 慢调用时间阈值
     */
    long slowCallDurationThreshold() default 60000;
    
    /**
     * 熔断持续时间
     */
    long waitDurationInOpenState() default 60000;
    
    /**
     * 时间单位
     */
    TimeUnit timeUnit() default TimeUnit.MILLISECONDS;
    
    /**
     * 滑动窗口大小
     */
    int slidingWindowSize() default 100;
    
    /**
     * 最小调用次数（达到此值才开始计算熔断）
     */
    int minimumNumberOfCalls() default 10;
    
    /**
     * 半开状态允许的最大调用数
     */
    int permittedNumberOfCallsInHalfOpenState() default 10;
    
    /**
     * 自动从半开转到关闭
     */
    boolean automaticTransitionFromOpenToHalfOpenEnabled() default true;
    
    /**
     * 熔断提示消息
     */
    String message() default "服务暂时不可用，请稍后再试";
    
    /**
     * 降级方法名（需在同一类中）
     */
    String fallbackMethod() default "";
}
