package com.xiaoming.guard.actuator;

import org.springframework.boot.actuate.endpoint.annotation.Endpoint;
import org.springframework.boot.actuate.endpoint.annotation.ReadOperation;
import org.springframework.boot.actuate.endpoint.annotation.Selector;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Interface Guard Actuator 端点
 * 提供限流、熔断等指标的监控
 * 
 * 访问地址：GET /actuator/interfaceGuard
 */
@Endpoint(id = "interfaceGuard")
public class InterfaceGuardEndpoint {
    
    // 限流统计
    private final Map<String, ApiMetrics> rateLimitMetrics = new ConcurrentHashMap<>();
    
    // 熔断统计
    private final Map<String, CircuitBreakerMetrics> circuitBreakerMetrics = new ConcurrentHashMap<>();
    
    // 全局统计
    private final AtomicLong totalRequests = new AtomicLong(0);
    private final AtomicLong totalPasses = new AtomicLong(0);
    private final AtomicLong totalBlocks = new AtomicLong(0);
    
    /**
     * 获取整体统计信息
     * GET /actuator/interfaceGuard
     */
    @ReadOperation
    public Map<String, Object> metrics() {
        Map<String, Object> result = new HashMap<>();
        
        // 全局统计
        Map<String, Object> global = new HashMap<>();
        long total = totalRequests.get();
        long passes = totalPasses.get();
        long blocks = totalBlocks.get();
        
        global.put("totalRequests", total);
        global.put("totalPasses", passes);
        global.put("totalBlocks", blocks);
        global.put("passRate", total > 0 ? String.format("%.2f%%", (double) passes / total * 100) : "0.00%");
        global.put("blockRate", total > 0 ? String.format("%.2f%%", (double) blocks / total * 100) : "0.00%");
        
        result.put("global", global);
        
        // 限流统计
        Map<String, Object> rateLimit = new HashMap<>();
        rateLimit.put("apiCount", rateLimitMetrics.size());
        
        // TOP 10 被限流接口
        Map<String, Long> topBlockedApis = new HashMap<>();
        rateLimitMetrics.entrySet().stream()
            .sorted((e1, e2) -> Long.compare(e2.getValue().getBlocks(), e1.getValue().getBlocks()))
            .limit(10)
            .forEach(e -> topBlockedApis.put(e.getKey(), e.getValue().getBlocks()));
        rateLimit.put("topBlockedApis", topBlockedApis);
        
        // 接口详情
        Map<String, Object> apiDetails = new HashMap<>();
        rateLimitMetrics.forEach((key, metrics) -> {
            Map<String, Object> detail = new HashMap<>();
            detail.put("requests", metrics.getRequests());
            detail.put("passes", metrics.getPasses());
            detail.put("blocks", metrics.getBlocks());
            detail.put("blockRate", metrics.getBlockRate());
            apiDetails.put(key, detail);
        });
        rateLimit.put("apiDetails", apiDetails);
        
        result.put("rateLimit", rateLimit);
        
        // 熔断统计
        Map<String, Object> circuitBreaker = new HashMap<>();
        long openCount = circuitBreakerMetrics.values().stream()
            .filter(m -> "OPEN".equals(m.getState()))
            .count();
        long halfOpenCount = circuitBreakerMetrics.values().stream()
            .filter(m -> "HALF_OPEN".equals(m.getState()))
            .count();
        long closedCount = circuitBreakerMetrics.values().stream()
            .filter(m -> "CLOSED".equals(m.getState()))
            .count();
        
        circuitBreaker.put("totalCircuits", circuitBreakerMetrics.size());
        circuitBreaker.put("openCircuits", openCount);
        circuitBreaker.put("halfOpenCircuits", halfOpenCount);
        circuitBreaker.put("closedCircuits", closedCount);
        
        Map<String, Object> circuitDetails = new HashMap<>();
        circuitBreakerMetrics.forEach((key, metrics) -> {
            Map<String, Object> detail = new HashMap<>();
            detail.put("state", metrics.getState());
            detail.put("failureRate", metrics.getFailureRate());
            detail.put("totalCalls", metrics.getTotalCalls());
            detail.put("failedCalls", metrics.getFailedCalls());
            circuitDetails.put(key, detail);
        });
        circuitBreaker.put("circuitDetails", circuitDetails);
        
        result.put("circuitBreaker", circuitBreaker);
        
        return result;
    }
    
    /**
     * 获取单个接口的统计信息
     * GET /actuator/interfaceGuard/{apiKey}
     */
    @ReadOperation
    public Map<String, Object> apiMetrics(@Selector String apiKey) {
        Map<String, Object> result = new HashMap<>();
        
        ApiMetrics metrics = rateLimitMetrics.get(apiKey);
        if (metrics != null) {
            result.put("api", apiKey);
            result.put("requests", metrics.getRequests());
            result.put("passes", metrics.getPasses());
            result.put("blocks", metrics.getBlocks());
            result.put("blockRate", metrics.getBlockRate());
            result.put("lastRequestTime", metrics.getLastRequestTime());
        } else {
            result.put("error", "API not found: " + apiKey);
        }
        
        return result;
    }
    
    /**
     * 记录限流请求（供切面调用）
     */
    public void recordRateLimitRequest(String key, boolean passed) {
        totalRequests.incrementAndGet();
        
        ApiMetrics metrics = rateLimitMetrics.computeIfAbsent(key, k -> new ApiMetrics());
        metrics.recordRequest(passed);
        
        if (passed) {
            totalPasses.incrementAndGet();
        } else {
            totalBlocks.incrementAndGet();
        }
    }
    
    /**
     * 记录熔断状态（供熔断器调用）
     */
    public void recordCircuitBreaker(String name, String state, double failureRate, 
                                     long totalCalls, long failedCalls) {
        CircuitBreakerMetrics metrics = circuitBreakerMetrics.computeIfAbsent(name, k -> new CircuitBreakerMetrics());
        metrics.updateState(state, failureRate, totalCalls, failedCalls);
    }
    
    /**
     * API 统计指标
     */
    public static class ApiMetrics {
        private final AtomicLong requests = new AtomicLong(0);
        private final AtomicLong passes = new AtomicLong(0);
        private final AtomicLong blocks = new AtomicLong(0);
        private volatile long lastRequestTime = 0;
        
        public void recordRequest(boolean passed) {
            requests.incrementAndGet();
            lastRequestTime = System.currentTimeMillis();
            if (passed) {
                passes.incrementAndGet();
            } else {
                blocks.incrementAndGet();
            }
        }
        
        public long getRequests() {
            return requests.get();
        }
        
        public long getPasses() {
            return passes.get();
        }
        
        public long getBlocks() {
            return blocks.get();
        }
        
        public String getBlockRate() {
            long total = requests.get();
            long block = blocks.get();
            return total > 0 ? String.format("%.2f%%", (double) block / total * 100) : "0.00%";
        }
        
        public long getLastRequestTime() {
            return lastRequestTime;
        }
    }
    
    /**
     * 熔断器统计指标
     */
    public static class CircuitBreakerMetrics {
        private volatile String state = "CLOSED";
        private volatile double failureRate = 0.0;
        private volatile long totalCalls = 0;
        private volatile long failedCalls = 0;
        private volatile long lastUpdateTime = 0;
        
        public void updateState(String state, double failureRate, long totalCalls, long failedCalls) {
            this.state = state;
            this.failureRate = failureRate;
            this.totalCalls = totalCalls;
            this.failedCalls = failedCalls;
            this.lastUpdateTime = System.currentTimeMillis();
        }
        
        public String getState() {
            return state;
        }
        
        public double getFailureRate() {
            return failureRate;
        }
        
        public long getTotalCalls() {
            return totalCalls;
        }
        
        public long getFailedCalls() {
            return failedCalls;
        }
        
        public long getLastUpdateTime() {
            return lastUpdateTime;
        }
    }
}
