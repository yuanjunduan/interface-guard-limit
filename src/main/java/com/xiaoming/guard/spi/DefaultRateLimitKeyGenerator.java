package com.xiaoming.guard.spi;

import com.xiaoming.guard.annotation.RateLimit;

import javax.servlet.http.HttpServletRequest;

/**
 * 默认限流 Key 生成器
 */
public class DefaultRateLimitKeyGenerator implements RateLimitKeyGenerator {
    
    @Override
    public String generate(HttpServletRequest request, RateLimit rateLimit, String methodName) {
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
