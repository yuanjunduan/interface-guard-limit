package com.xiaoming.guard.aspect;

import com.xiaoming.guard.annotation.CircuitBreaker;
import com.xiaoming.guard.config.InterfaceGuardProperties;
import com.xiaoming.guard.service.CircuitBreakerRegistry;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.annotation.Order;

import java.lang.reflect.Method;

/**
 * 熔断切面
 * 执行顺序：第4位（最后执行）
 */
@Aspect
@Order(4)
public class CircuitBreakerAspect {
    
    private final CircuitBreakerRegistry registry;
    private final InterfaceGuardProperties properties;
    
    public CircuitBreakerAspect(CircuitBreakerRegistry registry, InterfaceGuardProperties properties) {
        this.registry = registry;
        this.properties = properties;
    }
    
    @Around("@annotation(com.xiaoming.guard.annotation.CircuitBreaker)")
    public Object around(ProceedingJoinPoint point) throws Throwable {
        if (!properties.isEnabled() || !properties.getCircuitBreaker().isEnabled()) {
            return point.proceed();
        }
        
        MethodSignature signature = (MethodSignature) point.getSignature();
        Method method = signature.getMethod();
        CircuitBreaker circuitBreaker = method.getAnnotation(CircuitBreaker.class);
        
        // 获取熔断器名称
        String name = circuitBreaker.name();
        if (name.isEmpty()) {
            name = method.getDeclaringClass().getName() + "." + method.getName();
        }
        
        // 获取熔断器状态
        CircuitBreakerRegistry.CircuitBreakerState state = registry.getCircuitBreaker(name);
        
        // 检查是否允许请求
        if (!state.allowRequest()) {
            // 熔断器打开，执行降级逻辑
            return handleFallback(point, circuitBreaker, method, null);
        }
        
        try {
            // 执行目标方法
            Object result = point.proceed();
            // 记录成功
            state.recordSuccess();
            return result;
        } catch (Throwable throwable) {
            // 判断是否需要记录为失败（业务异常不计入熔断统计）
            if (isBusinessException(throwable)) {
                // 业务异常直接抛出，不计入熔断统计
                throw throwable;
            }
            
            // 记录失败（系统异常）
            state.recordFailure();
            
            // 执行降级逻辑
            return handleFallback(point, circuitBreaker, method, throwable);
        }
    }
    
    /**
     * 判断是否为业务异常（不计入熔断统计）
     * 业务异常：参数校验、权限不足、资源不存在等
     * 系统异常：网络超时、数据库连接失败、OOM等
     */
    private boolean isBusinessException(Throwable throwable) {
        // 1. 检查是否有 @BusinessException 标记（如果用户自定义）
        // 2. 根据异常类型判断
        String exceptionName = throwable.getClass().getSimpleName();
        
        // 常见业务异常类型
        return exceptionName.contains("IllegalArgument") ||
               exceptionName.contains("IllegalState") ||
               exceptionName.contains("Validation") ||
               exceptionName.contains("ConstraintViolation") ||
               exceptionName.contains("MethodArgumentNotValid") ||
               exceptionName.contains("Bind") ||
               exceptionName.contains("NoSuch") ||
               exceptionName.contains("NotFound") ||
               exceptionName.contains("Forbidden") ||
               exceptionName.contains("Unauthorized") ||
               // 自定义业务异常基类（如果存在）
               exceptionName.contains("Business") ||
               exceptionName.contains("Biz");
    }
    
    /**
     * 处理降级逻辑
     */
    private Object handleFallback(ProceedingJoinPoint point, CircuitBreaker circuitBreaker, Method method, Throwable cause) throws Throwable {
        String fallbackMethod = circuitBreaker.fallbackMethod();
        
        if (!fallbackMethod.isEmpty()) {
            try {
                // 查找降级方法（包括父类）
                Method fallback = findFallbackMethod(method.getDeclaringClass(), fallbackMethod, method.getParameterTypes());
                if (fallback == null) {
                    throw new CircuitBreakerException(circuitBreaker.message() + "，降级方法不存在: " + fallbackMethod);
                }
                return fallback.invoke(point.getTarget(), point.getArgs());
            } catch (Exception e) {
                // 降级方法执行失败，抛出熔断异常
                throw new CircuitBreakerException(circuitBreaker.message() + "，降级失败: " + e.getMessage());
            }
        } else {
            throw new CircuitBreakerException(circuitBreaker.message());
        }
    }
    
    /**
     * 查找降级方法（支持父类查找）
     */
    private Method findFallbackMethod(Class<?> clazz, String methodName, Class<?>[] paramTypes) {
        Class<?> currentClass = clazz;
        while (currentClass != null && currentClass != Object.class) {
            try {
                return currentClass.getDeclaredMethod(methodName, paramTypes);
            } catch (NoSuchMethodException e) {
                currentClass = currentClass.getSuperclass();
            }
        }
        return null;
    }
    
    /**
     * 熔断异常
     */
    public static class CircuitBreakerException extends RuntimeException {
        public CircuitBreakerException(String message) {
            super(message);
        }
    }
}
