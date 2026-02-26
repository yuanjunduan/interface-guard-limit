package com.xiaoming.guard.spi;

import com.xiaoming.guard.annotation.RateLimit;
import com.xiaoming.guard.util.IpUtils;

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
                key.append("ip:").append(IpUtils.getClientIp(request));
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
