package com.xiaoming.guard.aspect;

import com.xiaoming.guard.annotation.IpWhitelist;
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
 * IP 白名单切面
 * 执行顺序：第1位（最先执行）
 */
@Aspect
@Order(1)
public class IpWhitelistAspect {
    
    private final IpCheckService ipCheckService;
    
    public IpWhitelistAspect(IpCheckService ipCheckService) {
        this.ipCheckService = ipCheckService;
    }
    
    @Around("@annotation(com.xiaoming.guard.annotation.IpWhitelist)")
    public Object around(ProceedingJoinPoint point) throws Throwable {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return point.proceed();
        }
        
        HttpServletRequest request = attributes.getRequest();
        String clientIp = ipCheckService.getClientIp(request);
        
        // 获取注解上的白名单
        IpWhitelist annotation = null;
        try {
            annotation = point.getTarget().getClass()
                .getMethod(point.getSignature().getName())
                .getAnnotation(IpWhitelist.class);
        } catch (NoSuchMethodException e) {
            // 忽略
        }
        
        // 检查注解白名单
        if (annotation != null && annotation.value().length > 0) {
            Set<String> whitelist = new HashSet<>(Arrays.asList(annotation.value()));
            if (!whitelist.contains(clientIp)) {
                throw new IpWhitelistException(annotation.message());
            }
            return point.proceed();
        }
        
        // 检查全局白名单
        if (!ipCheckService.isWhitelisted(clientIp)) {
            throw new IpWhitelistException("您的 IP 不在允许访问列表中");
        }
        
        return point.proceed();
    }
    
    /**
     * IP 白名单异常
     */
    public static class IpWhitelistException extends RuntimeException {
        public IpWhitelistException(String message) {
            super(message);
        }
    }
}
