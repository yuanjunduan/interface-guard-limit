package com.xiaoming.guard.spi;

import com.xiaoming.guard.annotation.RateLimit;

import javax.servlet.http.HttpServletRequest;

/**
 * 限流 Key 生成器接口
 * 用于自定义限流 Key 的生成策略
 * 
 * 实现类可以通过 @Bean 注入 Spring 容器，自动生效
 */
@FunctionalInterface
public interface RateLimitKeyGenerator {
    
    /**
     * 生成限流 Key
     * 
     * @param request HTTP 请求
     * @param rateLimit 限流注解
     * @param methodName 方法名
     * @return 限流 Key
     */
    String generate(HttpServletRequest request, RateLimit rateLimit, String methodName);
}
