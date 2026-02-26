package com.xiaoming.guard.aspect;

import com.xiaoming.guard.annotation.RateLimit;
import com.xiaoming.guard.config.InterfaceGuardProperties;
import com.xiaoming.guard.service.RateLimitService;
import com.xiaoming.guard.service.SlidingWindowRateLimitService;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.annotation.Order;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;
import java.lang.reflect.Method;
import java.util.concurrent.TimeUnit;

/**
 * 限流切面
 * 执行顺序：第3位
 */
@Aspect
@Order(3)
public class RateLimitAspect {
    
    private final RateLimitService rateLimitService;
    private final ObjectProvider<SlidingWindowRateLimitService> slidingWindowServiceProvider;
    private final InterfaceGuardProperties properties;
    
    public RateLimitAspect(RateLimitService rateLimitService, 
                          ObjectProvider<SlidingWindowRateLimitService> slidingWindowServiceProvider,
                          InterfaceGuardProperties properties) {
        this.rateLimitService = rateLimitService;
        this.slidingWindowServiceProvider = slidingWindowServiceProvider;
        this.properties = properties;
    }
    
    @Around("@annotation(com.xiaoming.guard.annotation.RateLimit) || @annotation(com.xiaoming.guard.annotation.RateLimit.RateLimits)")
    public Object around(ProceedingJoinPoint point) throws Throwable {
        if (!properties.isEnabled()) {
            return point.proceed();
        }
        
        MethodSignature signature = (MethodSignature) point.getSignature();
        Method method = signature.getMethod();
        
        // 获取所有限流注解（支持重复标注）
        RateLimit[] rateLimits = method.getAnnotationsByType(RateLimit.class);
        if (rateLimits.length == 0) {
            return point.proceed();
        }
        
        // 获取当前请求
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return point.proceed();
        }
        
        HttpServletRequest request = attributes.getRequest();
        String methodName = method.getDeclaringClass().getName() + "." + method.getName();
        
        // 依次检查每个限流规则
        for (RateLimit rateLimit : rateLimits) {
            // 构建限流 key
            String key = rateLimitService.buildKey(request, rateLimit, methodName);
            
            // 根据算法选择限流方式
            boolean acquired;
            if (rateLimit.algorithm() == RateLimit.Algorithm.SLIDING_WINDOW) {
                // 滑动窗口算法 - 需要 SlidingWindowRateLimitService
                SlidingWindowRateLimitService slidingWindowService = slidingWindowServiceProvider.getIfAvailable();
                if (slidingWindowService == null) {
                    // 没有滑动窗口服务，降级为令牌桶算法
                    double qps = rateLimit.qps();
                    if (rateLimit.capacity() > 0) {
                        qps = rateLimit.capacity();
                    }
                    acquired = rateLimitService.tryAcquire(key, qps, rateLimit.timeout());
                } else {
                    long windowSize = rateLimit.windowUnit().toMillis(rateLimit.window());
                    acquired = slidingWindowService.tryAcquire(key, (long) rateLimit.qps(), windowSize);
                }
            } else {
                // 令牌桶算法
                double qps = rateLimit.qps();
                // 如果配置了容量，使用容量作为限流值
                if (rateLimit.capacity() > 0) {
                    qps = rateLimit.capacity();
                }
                acquired = rateLimitService.tryAcquire(key, qps, rateLimit.timeout());
            }
            
            if (!acquired) {
                throw new RateLimitException(rateLimit.message());
            }
        }
        
        return point.proceed();
    }
    
    /**
     * 限流异常
     */
    public static class RateLimitException extends RuntimeException {
        public RateLimitException(String message) {
            super(message);
        }
    }
}
