package com.xiaoming.guard.service;

import com.xiaoming.guard.annotation.RateLimit;

import javax.servlet.http.HttpServletRequest;

/**
 * 限流服务接口
 */
public interface RateLimitService {
    
    /**
     * 尝试获取令牌
     * 
     * @param key 限流 key
     * @param qps 每秒请求数
     * @param timeout 等待时间
     * @return 是否获取成功
     */
    boolean tryAcquire(String key, double qps, long timeout);
    
    /**
     * 构建限流 key
     * 
     * @param request 请求对象
     * @param rateLimit 限流注解
     * @param methodName 方法名
     * @return 限流 key
     */
    String buildKey(HttpServletRequest request, RateLimit rateLimit, String methodName);
    
    /**
     * 获取客户端 IP
     * 
     * @param request 请求对象
     * @return IP 地址
     */
    default String getClientIp(HttpServletRequest request) {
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
        // 多个代理情况，取第一个 IP
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }
}
