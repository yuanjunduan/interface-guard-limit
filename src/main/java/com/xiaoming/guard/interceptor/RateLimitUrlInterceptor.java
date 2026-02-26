package com.xiaoming.guard.interceptor;

import com.xiaoming.guard.config.InterfaceGuardProperties;
import com.xiaoming.guard.service.RateLimitService;
import com.xiaoming.guard.service.SlidingWindowRateLimitService;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.List;

/**
 * URL 限流拦截器
 * 基于 YAML 配置的限流规则（无注解方式）
 */
public class RateLimitUrlInterceptor implements HandlerInterceptor {
    
    private final InterfaceGuardProperties properties;
    private final RateLimitService rateLimitService;
    private final SlidingWindowRateLimitService slidingWindowService;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();
    
    public RateLimitUrlInterceptor(InterfaceGuardProperties properties,
                                   RateLimitService rateLimitService,
                                   SlidingWindowRateLimitService slidingWindowService) {
        this.properties = properties;
        this.rateLimitService = rateLimitService;
        this.slidingWindowService = slidingWindowService;
    }
    
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if (!properties.isEnabled()) {
            return true;
        }
        
        String requestUri = request.getRequestURI();
        List<InterfaceGuardProperties.RateLimitRule> rules = properties.getRateLimitRules();
        
        // 遍历规则，找到匹配的规则
        for (InterfaceGuardProperties.RateLimitRule rule : rules) {
            if (pathMatcher.match(rule.getPattern(), requestUri)) {
                // 构建限流 key
                String key = buildKey(request, rule);
                
                // 执行限流
                boolean acquired;
                if (rule.getAlgorithm().name().equals("SLIDING_WINDOW")) {
                    long windowSize = rule.getWindowUnit().toMillis(rule.getWindow());
                    acquired = slidingWindowService.tryAcquire(key, (long) rule.getQps(), windowSize);
                } else {
                    double qps = rule.getQps();
                    if (rule.getCapacity() > 0) {
                        qps = rule.getCapacity();
                    }
                    acquired = rateLimitService.tryAcquire(key, qps, 0);
                }
                
                if (!acquired) {
                    // 限流触发
                    response.setStatus(429);
                    response.setContentType("application/json;charset=UTF-8");
                    response.getWriter().write("{\"code\":429,\"message\":\"" + rule.getMessage() + "\"}");
                    return false;
                }
                
                // 匹配到规则即停止（取第一个匹配的规则）
                break;
            }
        }
        
        return true;
    }
    
    /**
     * 构建限流 key
     */
    private String buildKey(HttpServletRequest request, InterfaceGuardProperties.RateLimitRule rule) {
        StringBuilder key = new StringBuilder();
        key.append("url:").append(rule.getPattern());
        
        switch (rule.getScope()) {
            case IP:
                key.append(":ip:").append(getClientIp(request));
                break;
            case USER:
                String userId = request.getHeader("X-User-Id");
                key.append(":user:").append(userId != null ? userId : "anonymous");
                break;
            case API:
                key.append(":api:").append(request.getRequestURI());
                break;
            case DEFAULT:
            default:
                // 全局模式，不加额外标识
                break;
        }
        
        return key.toString();
    }
    
    /**
     * 获取客户端 IP
     */
    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("HTTP_CLIENT_IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("HTTP_X_FORWARDED_FOR");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }
}
