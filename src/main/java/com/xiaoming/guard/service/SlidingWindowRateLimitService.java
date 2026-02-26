package com.xiaoming.guard.service;

import com.xiaoming.guard.config.InterfaceGuardProperties;
import org.redisson.api.RScript;
import org.redisson.api.RedissonClient;
import org.redisson.client.codec.StringCodec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 滑动窗口限流服务
 * 基于 Redis ZSET 实现分布式滑动窗口
 * Redis 不可用时降级为本地内存实现
 */
public class SlidingWindowRateLimitService {
    
    private static final Logger logger = LoggerFactory.getLogger(SlidingWindowRateLimitService.class);
    
    // Redis Lua 脚本：滑动窗口限流
    private static final String SLIDE_WINDOW_LUA = 
        "local key = KEYS[1] " +
        "local window = tonumber(ARGV[1]) " +
        "local limit = tonumber(ARGV[2]) " +
        "local now = tonumber(ARGV[3]) " +
        "local member = ARGV[4] " +
        "local start = now - window " +
        "redis.call('zremrangeByScore', key, 0, start) " +
        "local current = redis.call('zcard', key) " +
        "if current < limit then " +
        "    redis.call('zadd', key, now, member) " +
        "    redis.call('expire', key, math.ceil(window / 1000)) " +
        "    return 1 " +
        "else " +
        "    return 0 " +
        "end";
    
    private final RedissonClient redissonClient;
    private final InterfaceGuardProperties properties;
    
    // 本地滑动窗口缓存（降级用）
    private final ConcurrentHashMap<String, LocalSlidingWindow> localWindows = new ConcurrentHashMap<>();
    
    // Redis 健康状态
    private volatile boolean redisHealthy = true;
    private volatile long lastCheckTime = 0;
    private volatile long checkInterval = 5000;
    private static final long MIN_CHECK_INTERVAL = 5000;
    private static final long MAX_CHECK_INTERVAL = 300000;
    private static final double BACKOFF_MULTIPLIER = 2.0;
    
    public SlidingWindowRateLimitService(RedissonClient redissonClient, InterfaceGuardProperties properties) {
        this.redissonClient = redissonClient;
        this.properties = properties;
    }
    
    /**
     * 尝试获取令牌（滑动窗口）
     * 
     * @param key 限流 key
     * @param limit 窗口内最大请求数
     * @param windowSize 窗口大小（毫秒）
     * @return 是否允许通过
     */
    public boolean tryAcquire(String key, long limit, long windowSize) {
        if (!isRedisHealthy()) {
            return tryAcquireLocal(key, limit, windowSize);
        }
        
        try {
            String redisKey = properties.getRedisKeyPrefix() + "sliding_window:" + key;
            long now = System.currentTimeMillis();
            String member = now + "-" + Thread.currentThread().getId();
            
            // 执行 Lua 脚本
            Long result = redissonClient.getScript(StringCodec.INSTANCE).eval(
                RScript.Mode.READ_WRITE,
                SLIDE_WINDOW_LUA,
                RScript.ReturnType.INTEGER,
                Collections.singletonList(redisKey),
                String.valueOf(windowSize),
                String.valueOf(limit),
                String.valueOf(now),
                member
            );
            
            redisHealthy = true;
            return result != null && result == 1;
            
        } catch (Exception e) {
            redisHealthy = false;
            logger.warn("Redis 滑动窗口限流异常，降级为本地实现: key={}, error={}", key, e.getMessage());
            return tryAcquireLocal(key, limit, windowSize);
        }
    }
    
    /**
     * 本地滑动窗口实现（降级用）
     */
    private boolean tryAcquireLocal(String key, long limit, long windowSize) {
        LocalSlidingWindow window = localWindows.computeIfAbsent(key, k -> new LocalSlidingWindow());
        return window.tryAcquire(limit, windowSize);
    }
    
    /**
     * 检查 Redis 健康状态
     */
    private boolean isRedisHealthy() {
        long now = System.currentTimeMillis();
        
        if (now - lastCheckTime < checkInterval) {
            return redisHealthy;
        }
        
        lastCheckTime = now;
        
        try {
            redissonClient.getKeys().count();
            if (!redisHealthy) {
                logger.info("Redis 连接恢复，滑动窗口限流切换回分布式模式");
            }
            redisHealthy = true;
            checkInterval = MIN_CHECK_INTERVAL;
            return true;
        } catch (Exception e) {
            if (redisHealthy) {
                logger.warn("Redis 连接异常，滑动窗口限流将降级为本地模式: {}", e.getMessage());
            }
            redisHealthy = false;
            checkInterval = Math.min((long)(checkInterval * BACKOFF_MULTIPLIER), MAX_CHECK_INTERVAL);
            return false;
        }
    }
    
    /**
     * 本地滑动窗口实现
     */
    private static class LocalSlidingWindow {
        
        private final ConcurrentHashMap<Long, AtomicInteger> timeWindows = new ConcurrentHashMap<>();
        private volatile long lastCleanup = System.currentTimeMillis();
        
        public synchronized boolean tryAcquire(long limit, long windowSize) {
            long now = System.currentTimeMillis();
            long windowStart = now - windowSize;
            
            // 清理过期窗口
            if (now - lastCleanup > windowSize) {
                timeWindows.keySet().removeIf(time -> time < windowStart);
                lastCleanup = now;
            }
            
            // 统计当前窗口内请求数
            long currentCount = timeWindows.entrySet().stream()
                .filter(entry -> entry.getKey() >= windowStart)
                .mapToInt(entry -> entry.getValue().get())
                .sum();
            
            if (currentCount < limit) {
                // 按秒聚合，减少内存占用
                long second = now / 1000;
                timeWindows.computeIfAbsent(second * 1000, k -> new AtomicInteger(0)).incrementAndGet();
                return true;
            }
            
            return false;
        }
    }
}
