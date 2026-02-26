package com.xiaoming.guard.service;

import com.xiaoming.guard.annotation.RateLimit;
import com.xiaoming.guard.config.InterfaceGuardProperties;
import com.google.common.util.concurrent.RateLimiter;

import javax.servlet.http.HttpServletRequest;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * 本地限流服务（基于 Guava RateLimiter）
 * 适用于单机部署或 Redis 不可用时的降级方案
 */
public class LocalRateLimitService implements RateLimitService {
    
    private final ConcurrentHashMap<String, RateLimiter> limiters = new ConcurrentHashMap<>();
    private final InterfaceGuardProperties properties;
    
    public LocalRateLimitService(InterfaceGuardProperties properties) {
        this.properties = properties;
    }
    
    @Override
    public boolean tryAcquire(String key, double qps, long timeout) {
        RateLimiter rateLimiter = limiters.computeIfAbsent(key, k -> RateLimiter.create(qps));
        
        // 动态调整 QPS
        if (rateLimiter.getRate() != qps) {
            rateLimiter.setRate(qps);
        }
        
        if (timeout > 0) {
            return rateLimiter.tryAcquire(timeout, TimeUnit.SECONDS);
        } else {
            return rateLimiter.tryAcquire();
        }
    }
    
    @Override
    public String buildKey(HttpServletRequest request, RateLimit rateLimit, String methodName) {
        StringBuilder key = new StringBuilder();
        
        switch (rateLimit.limitType()) {
            case IP:
                key.append("ip:").append(getClientIp(request));
                break;
            case USER:
                String userId = request.getHeader("X-User-Id");
                key.append("user:").append(userId != null ? userId : "anonymous");
                break;
            case API:
                key.append("api:").append(methodName);
                break;
            case CUSTOM:
                key.append("custom:").append(methodName);
                break;
            case DEFAULT:
            default:
                key.append("global:").append(methodName);
                break;
        }
        
        return key.toString();
    }
}
