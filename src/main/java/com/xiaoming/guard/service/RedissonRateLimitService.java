package com.xiaoming.guard.service;

import com.xiaoming.guard.annotation.RateLimit;
import com.xiaoming.guard.config.InterfaceGuardProperties;
import com.google.common.util.concurrent.RateLimiter;
import org.redisson.api.RRateLimiter;
import org.redisson.api.RateIntervalUnit;
import org.redisson.api.RateType;
import org.redisson.api.RedissonClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.servlet.http.HttpServletRequest;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * 基于 Redisson 的分布式限流服务
 * 支持 Redis 异常时降级为本地内存限流
 */
public class RedissonRateLimitService implements RateLimitService {
    
    private static final Logger logger = LoggerFactory.getLogger(RedissonRateLimitService.class);
    
    private final RedissonClient redissonClient;
    private final InterfaceGuardProperties properties;
    
    // 本地限流器缓存（用于降级）
    private final ConcurrentHashMap<String, RateLimiter> localLimiters = new ConcurrentHashMap<>();
    
    // Redis 健康状态
    private volatile boolean redisHealthy = true;
    private volatile long lastCheckTime = 0;
    private volatile long checkInterval = 30000; // 初始检查间隔：30秒
    private static final long MIN_CHECK_INTERVAL = 5000;      // 最小间隔：5秒
    private static final long MAX_CHECK_INTERVAL = 300000;    // 最大间隔：5分钟
    private static final double BACKOFF_MULTIPLIER = 2.0;     // 退避倍数
    
    public RedissonRateLimitService(RedissonClient redissonClient, InterfaceGuardProperties properties) {
        this.redissonClient = redissonClient;
        this.properties = properties;
    }
    
    @Override
    public boolean tryAcquire(String key, double qps, long timeout) {
        // 检查 Redis 健康状态
        if (!isRedisHealthy()) {
            // Redis 不可用，降级为本地限流
            return tryAcquireWithLocalFallback(key, qps, timeout);
        }
        
        try {
            String redisKey = properties.getRedisKeyPrefix() + "rate_limit:" + key;
            RRateLimiter rateLimiter = redissonClient.getRateLimiter(redisKey);
            
            // 初始化限流器（如果未初始化）
            if (!rateLimiter.isExists()) {
                rateLimiter.trySetRate(
                    RateType.OVERALL, 
                    (long) qps, 
                    1, 
                    RateIntervalUnit.SECONDS
                );
            }
            
            boolean acquired;
            if (timeout > 0) {
                acquired = rateLimiter.tryAcquire(1, timeout, TimeUnit.SECONDS);
            } else {
                acquired = rateLimiter.tryAcquire();
            }
            
            // 标记 Redis 健康
            redisHealthy = true;
            return acquired;
            
        } catch (Exception e) {
            // Redis 操作异常，标记为不健康
            redisHealthy = false;
            logger.warn("Redis 限流异常，降级为本地限流: key={}, error={}", key, e.getMessage());
            
            // 降级为本地限流
            return tryAcquireWithLocalFallback(key, qps, timeout);
        }
    }
    
    /**
     * 本地内存限流（降级方案）
     */
    private boolean tryAcquireWithLocalFallback(String key, double qps, long timeout) {
        if (!properties.getRateLimitFallback().isEnabled()) {
            // 降级开关关闭，直接放行
            logger.debug("降级开关关闭，直接放行: key={}", key);
            return true;
        }
        
        // 使用配置的降级 QPS
        double fallbackQps = properties.getRateLimitFallback().getFallbackQps();
        
        RateLimiter rateLimiter = localLimiters.computeIfAbsent(key, k -> {
            if (properties.getRateLimitFallback().isLogFallback()) {
                logger.info("创建本地限流器（降级）: key={}, qps={}", k, fallbackQps);
            }
            return RateLimiter.create(fallbackQps);
        });
        
        // 动态调整 QPS
        if (rateLimiter.getRate() != fallbackQps) {
            rateLimiter.setRate(fallbackQps);
        }
        
        boolean acquired;
        if (timeout > 0) {
            acquired = rateLimiter.tryAcquire(timeout, TimeUnit.SECONDS);
        } else {
            acquired = rateLimiter.tryAcquire();
        }
        
        if (properties.getRateLimitFallback().isLogFallback()) {
            logger.debug("本地限流（降级）结果: key={}, acquired={}", key, acquired);
        }
        
        return acquired;
    }
    
    /**
     * 检查 Redis 健康状态（带指数退避）
     */
    private boolean isRedisHealthy() {
        long now = System.currentTimeMillis();
        
        // 如果上次检查在间隔时间内，直接返回缓存状态
        if (now - lastCheckTime < checkInterval) {
            return redisHealthy;
        }
        
        lastCheckTime = now;
        
        try {
            // 简单的健康检查
            redissonClient.getKeys().count();
            
            // Redis 恢复，重置检查间隔
            if (!redisHealthy) {
                logger.info("Redis 连接恢复，限流切换回分布式模式");
            }
            redisHealthy = true;
            checkInterval = MIN_CHECK_INTERVAL; // 恢复后使用最小间隔
            return true;
            
        } catch (Exception e) {
            if (redisHealthy) {
                // 状态变化时记录日志
                logger.warn("Redis 连接异常，限流将降级为本地模式: {}", e.getMessage());
            }
            redisHealthy = false;
            
            // 指数退避：增加检查间隔
            checkInterval = Math.min((long)(checkInterval * BACKOFF_MULTIPLIER), MAX_CHECK_INTERVAL);
            logger.debug("Redis 健康检查间隔调整为: {}ms", checkInterval);
            
            return false;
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
                // 从请求中获取用户 ID（需根据实际认证方式调整）
                String userId = request.getHeader("X-User-Id");
                key.append("user:").append(userId != null ? userId : "anonymous");
                break;
            case API:
                key.append("api:").append(methodName);
                break;
            case CUSTOM:
                // 自定义 key，可以从请求参数或 header 中获取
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
