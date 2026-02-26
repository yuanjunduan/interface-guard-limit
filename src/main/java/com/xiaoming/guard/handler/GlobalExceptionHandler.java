package com.xiaoming.guard.handler;

import com.xiaoming.guard.aspect.CircuitBreakerAspect;
import com.xiaoming.guard.aspect.IpBlacklistAspect;
import com.xiaoming.guard.aspect.IpWhitelistAspect;
import com.xiaoming.guard.aspect.RateLimitAspect;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 全局异常处理器
 * 统一处理限流、熔断等异常
 */
@RestControllerAdvice
public class GlobalExceptionHandler {
    
    /**
     * 限流异常处理
     */
    @ExceptionHandler(RateLimitAspect.RateLimitException.class)
    public ResponseEntity<Map<String, Object>> handleRateLimitException(RateLimitAspect.RateLimitException e) {
        Map<String, Object> response = new HashMap<>();
        response.put("code", 429);
        response.put("message", e.getMessage());
        response.put("timestamp", LocalDateTime.now().toString());
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(response);
    }
    
    /**
     * 熔断异常处理
     */
    @ExceptionHandler(CircuitBreakerAspect.CircuitBreakerException.class)
    public ResponseEntity<Map<String, Object>> handleCircuitBreakerException(CircuitBreakerAspect.CircuitBreakerException e) {
        Map<String, Object> response = new HashMap<>();
        response.put("code", 503);
        response.put("message", e.getMessage());
        response.put("timestamp", LocalDateTime.now().toString());
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(response);
    }
    
    /**
     * IP 黑名单异常处理
     */
    @ExceptionHandler(IpBlacklistAspect.IpBlacklistException.class)
    public ResponseEntity<Map<String, Object>> handleIpBlacklistException(IpBlacklistAspect.IpBlacklistException e) {
        Map<String, Object> response = new HashMap<>();
        response.put("code", 403);
        response.put("message", e.getMessage());
        response.put("timestamp", LocalDateTime.now().toString());
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(response);
    }
    
    /**
     * IP 白名单异常处理
     */
    @ExceptionHandler(IpWhitelistAspect.IpWhitelistException.class)
    public ResponseEntity<Map<String, Object>> handleIpWhitelistException(IpWhitelistAspect.IpWhitelistException e) {
        Map<String, Object> response = new HashMap<>();
        response.put("code", 403);
        response.put("message", e.getMessage());
        response.put("timestamp", LocalDateTime.now().toString());
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(response);
    }
}
