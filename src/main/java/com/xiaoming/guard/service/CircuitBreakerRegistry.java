package com.xiaoming.guard.service;

import com.xiaoming.guard.config.InterfaceGuardProperties;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 熔断器注册表
 * 管理所有熔断器的状态
 */
public class CircuitBreakerRegistry {
    
    private final ConcurrentHashMap<String, CircuitBreakerState> circuitBreakers = new ConcurrentHashMap<>();
    private final InterfaceGuardProperties properties;
    
    public CircuitBreakerRegistry(InterfaceGuardProperties properties) {
        this.properties = properties;
    }
    
    /**
     * 获取或创建熔断器状态
     */
    public CircuitBreakerState getCircuitBreaker(String name) {
        return circuitBreakers.computeIfAbsent(name, k -> new CircuitBreakerState(
            properties.getCircuitBreaker().getFailureRateThreshold(),
            properties.getCircuitBreaker().getWaitDurationInOpenState(),
            properties.getCircuitBreaker().getSlidingWindowSize(),
            properties.getCircuitBreaker().getMinimumNumberOfCalls()
        ));
    }
    
    /**
     * 熔断器状态类
     */
    public static class CircuitBreakerState {
        
        // 熔断器状态枚举
        public enum State {
            CLOSED,     // 关闭状态 - 正常处理请求
            OPEN,       // 打开状态 - 拒绝请求
            HALF_OPEN   // 半开状态 - 尝试恢复
        }
        
        private volatile State state = State.CLOSED;
        private final AtomicInteger successCount = new AtomicInteger(0);
        private final AtomicInteger failureCount = new AtomicInteger(0);
        private final AtomicLong lastFailureTime = new AtomicLong(0);
        private final AtomicLong openTime = new AtomicLong(0);
        
        private final int failureRateThreshold;
        private final long waitDurationInOpenState;
        private final int slidingWindowSize;
        private final int minimumNumberOfCalls;
        
        // 滑动窗口记录
        private final ConcurrentHashMap<Long, Boolean> callRecords = new ConcurrentHashMap<>();
        
        public CircuitBreakerState(int failureRateThreshold, long waitDurationInOpenState, 
                                   int slidingWindowSize, int minimumNumberOfCalls) {
            this.failureRateThreshold = failureRateThreshold;
            this.waitDurationInOpenState = waitDurationInOpenState;
            this.slidingWindowSize = slidingWindowSize;
            this.minimumNumberOfCalls = minimumNumberOfCalls;
        }
        
        /**
         * 是否允许请求通过
         */
        public synchronized boolean allowRequest() {
            long now = System.currentTimeMillis();
            
            switch (state) {
                case CLOSED:
                    return true;
                case OPEN:
                    // 检查是否超过熔断持续时间
                    if (now - openTime.get() >= waitDurationInOpenState) {
                        state = State.HALF_OPEN;
                        resetCounters();
                        return true;
                    }
                    return false;
                case HALF_OPEN:
                    return true;
                default:
                    return true;
            }
        }
        
        /**
         * 记录成功
         */
        public synchronized void recordSuccess() {
            long now = System.currentTimeMillis();
            callRecords.put(now, true);
            
            if (state == State.HALF_OPEN) {
                successCount.incrementAndGet();
                // 半开状态下连续成功则关闭熔断器
                if (successCount.get() >= 3) {
                    state = State.CLOSED;
                    resetCounters();
                }
            }
            
            cleanupOldRecords(now);
        }
        
        /**
         * 记录失败
         */
        public synchronized void recordFailure() {
            long now = System.currentTimeMillis();
            callRecords.put(now, false);
            failureCount.incrementAndGet();
            lastFailureTime.set(now);
            
            if (state == State.HALF_OPEN) {
                // 半开状态下失败则重新打开
                openCircuit();
                return;
            }
            
            // 检查是否需要熔断
            if (shouldOpenCircuit()) {
                openCircuit();
            }
            
            cleanupOldRecords(now);
        }
        
        /**
         * 是否应该熔断
         */
        private boolean shouldOpenCircuit() {
            if (callRecords.size() < minimumNumberOfCalls) {
                return false;
            }
            
            long failureCount = callRecords.values().stream().filter(v -> !v).count();
            int totalCount = callRecords.size();
            
            double failureRate = (double) failureCount / totalCount * 100;
            return failureRate >= failureRateThreshold;
        }
        
        /**
         * 打开熔断器
         */
        private void openCircuit() {
            state = State.OPEN;
            openTime.set(System.currentTimeMillis());
        }
        
        /**
         * 重置计数器
         */
        private void resetCounters() {
            successCount.set(0);
            failureCount.set(0);
            callRecords.clear();
        }
        
        /**
         * 清理过期记录
         */
        private void cleanupOldRecords(long now) {
            long cutoff = now - 60000; // 保留最近 60 秒的记录
            callRecords.keySet().removeIf(key -> key < cutoff);
        }
        
        public State getState() {
            return state;
        }
    }
}
