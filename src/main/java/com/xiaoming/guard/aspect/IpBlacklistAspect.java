package com.xiaoming.guard.aspect;

import com.xiaoming.guard.annotation.IpBlacklist;
import com.xiaoming.guard.service.IpCheckService;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.core.annotation.Order;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * IP 黑名单切面
 * 执行顺序：第2位
 */
@Aspect
@Order(2)
public class IpBlacklistAspect {
    
    private final IpCheckService ipCheckService;
    
    public IpBlacklistAspect(IpCheckService ipCheckService) {
        this.ipCheckService = ipCheckService;
    }
    
    @Around("@annotation(com.xiaoming.guard.annotation.IpBlacklist)")
    public Object around(ProceedingJoinPoint point) throws Throwable {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return point.proceed();
        }
        
        HttpServletRequest request = attributes.getRequest();
        String clientIp = ipCheckService.getClientIp(request);
        
        // 获取注解上的黑名单
        IpBlacklist annotation = null;
        try {
            annotation = point.getTarget().getClass()
                .getMethod(point.getSignature().getName())
                .getAnnotation(IpBlacklist.class);
        } catch (NoSuchMethodException e) {
            // 忽略
        }
        
        // 检查注解黑名单
        if (annotation != null && annotation.value().length > 0) {
            Set<String> blacklist = new HashSet<>(Arrays.asList(annotation.value()));
            if (blacklist.contains(clientIp)) {
                throw new IpBlacklistException(annotation.message());
            }
        }
        
        // 检查全局黑名单
        if (ipCheckService.isBlacklisted(clientIp)) {
            throw new IpBlacklistException("您的 IP 已被限制访问");
        }
        
        return point.proceed();
    }
    
    /**
     * IP 黑名单异常
     */
    public static class IpBlacklistException extends RuntimeException {
        public IpBlacklistException(String message) {
            super(message);
        }
    }
}
