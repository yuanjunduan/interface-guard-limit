package com.xiaoming.guard.config;

import com.xiaoming.guard.annotation.RateLimit;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 接口防护配置属性
 */
@ConfigurationProperties(prefix = "interface.guard")
public class InterfaceGuardProperties {
    
    /**
     * 是否启用
     */
    private boolean enabled = false;
    
    /**
     * 全局 QPS 限流
     */
    private double globalQps = 1000;
    
    /**
     * Redis Key 前缀
     */
    private String redisKeyPrefix = "guard:";
    
    /**
     * 黑名单 IP 列表
     */
    private List<String> blacklist = new ArrayList<>();
    
    /**
     * 白名单 IP 列表
     */
    private List<String> whitelist = new ArrayList<>();
    
    /**
     * 熔断配置
     */
    private CircuitBreaker circuitBreaker = new CircuitBreaker();
    
    /**
     * 限流降级配置
     */
    private RateLimitFallback rateLimitFallback = new RateLimitFallback();
    
    /**
     * 集群配置
     */
    private Cluster cluster = new Cluster();
    
    /**
     * URL 限流规则列表（YAML 配置方式）
     */
    private List<RateLimitRule> rateLimitRules = new ArrayList<>();
    
    public boolean isEnabled() {
        return enabled;
    }
    
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
    
    public double getGlobalQps() {
        return globalQps;
    }
    
    public void setGlobalQps(double globalQps) {
        this.globalQps = globalQps;
    }
    
    public String getRedisKeyPrefix() {
        return redisKeyPrefix;
    }
    
    public void setRedisKeyPrefix(String redisKeyPrefix) {
        this.redisKeyPrefix = redisKeyPrefix;
    }
    
    public List<String> getBlacklist() {
        return blacklist;
    }
    
    public void setBlacklist(List<String> blacklist) {
        this.blacklist = blacklist;
    }
    
    public List<String> getWhitelist() {
        return whitelist;
    }
    
    public void setWhitelist(List<String> whitelist) {
        this.whitelist = whitelist;
    }
    
    public CircuitBreaker getCircuitBreaker() {
        return circuitBreaker;
    }
    
    public void setCircuitBreaker(CircuitBreaker circuitBreaker) {
        this.circuitBreaker = circuitBreaker;
    }
    
    public RateLimitFallback getRateLimitFallback() {
        return rateLimitFallback;
    }
    
    public void setRateLimitFallback(RateLimitFallback rateLimitFallback) {
        this.rateLimitFallback = rateLimitFallback;
    }
    
    public Cluster getCluster() {
        return cluster;
    }
    
    public void setCluster(Cluster cluster) {
        this.cluster = cluster;
    }
    
    /**
     * 熔断配置类
     */
    public static class CircuitBreaker {
        
        /**
         * 是否启用熔断
         */
        private boolean enabled = true;
        
        /**
         * 失败率阈值
         */
        private int failureRateThreshold = 50;
        
        /**
         * 熔断持续时间（毫秒）
         */
        private long waitDurationInOpenState = 60000;
        
        /**
         * 滑动窗口大小
         */
        private int slidingWindowSize = 100;
        
        /**
         * 最小调用次数
         */
        private int minimumNumberOfCalls = 10;
        
        public boolean isEnabled() {
            return enabled;
        }
        
        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }
        
        public int getFailureRateThreshold() {
            return failureRateThreshold;
        }
        
        public void setFailureRateThreshold(int failureRateThreshold) {
            this.failureRateThreshold = failureRateThreshold;
        }
        
        public long getWaitDurationInOpenState() {
            return waitDurationInOpenState;
        }
        
        public void setWaitDurationInOpenState(long waitDurationInOpenState) {
            this.waitDurationInOpenState = waitDurationInOpenState;
        }
        
        public int getSlidingWindowSize() {
            return slidingWindowSize;
        }
        
        public void setSlidingWindowSize(int slidingWindowSize) {
            this.slidingWindowSize = slidingWindowSize;
        }
        
        public int getMinimumNumberOfCalls() {
            return minimumNumberOfCalls;
        }
        
        public void setMinimumNumberOfCalls(int minimumNumberOfCalls) {
            this.minimumNumberOfCalls = minimumNumberOfCalls;
        }
    }
    
    /**
     * 限流降级配置类
     */
    public static class RateLimitFallback {
        
        /**
         * 当限流异常或 Redis 不可用时，是否降级为内存限流
         */
        private boolean enabled = true;
        
        /**
         * 降级后的 QPS 限制（内存限流）
         */
        private double fallbackQps = 100;
        
        /**
         * 是否记录降级日志
         */
        private boolean logFallback = true;
        
        public boolean isEnabled() {
            return enabled;
        }
        
        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }
        
        public double getFallbackQps() {
            return fallbackQps;
        }
        
        public void setFallbackQps(double fallbackQps) {
            this.fallbackQps = fallbackQps;
        }
        
        public boolean isLogFallback() {
            return logFallback;
        }
        
        public void setLogFallback(boolean logFallback) {
            this.logFallback = logFallback;
        }
    }
    
    /**
     * 集群配置类
     */
    public static class Cluster {
        
        /**
         * 是否启用集群模式（使用 Redis 存储共享状态）
         */
        private boolean enabled = false;
        
        /**
         * 熔断器是否使用 Redis 存储状态
         */
        private boolean circuitBreakerRedis = false;
        
        /**
         * IP 黑白名单是否使用 Redis 存储
         */
        private boolean ipListRedis = false;
        
        /**
         * IP 列表本地缓存时间（秒）
         */
        private int ipListLocalCacheSeconds = 60;
        
        /**
         * Redis 配置选择器
         * 默认使用默认 Redis 连接，可配置为自定义名称（如 "cache", "session" 等）
         */
        private String redisTemplate = "default";
        
        /**
         * 独立 Redis 配置（用于 interface-guard 专用 Redis）
         */
        private StandaloneRedis standaloneRedis;
        
        public boolean isEnabled() {
            return enabled;
        }
        
        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }
        
        public boolean isCircuitBreakerRedis() {
            return circuitBreakerRedis;
        }
        
        public void setCircuitBreakerRedis(boolean circuitBreakerRedis) {
            this.circuitBreakerRedis = circuitBreakerRedis;
        }
        
        public boolean isIpListRedis() {
            return ipListRedis;
        }
        
        public void setIpListRedis(boolean ipListRedis) {
            this.ipListRedis = ipListRedis;
        }
        
        public int getIpListLocalCacheSeconds() {
            return ipListLocalCacheSeconds;
        }
        
        public void setIpListLocalCacheSeconds(int ipListLocalCacheSeconds) {
            this.ipListLocalCacheSeconds = ipListLocalCacheSeconds;
        }
        
        public String getRedisTemplate() {
            return redisTemplate;
        }
        
        public void setRedisTemplate(String redisTemplate) {
            this.redisTemplate = redisTemplate;
        }
        
        public StandaloneRedis getStandaloneRedis() {
            return standaloneRedis;
        }
        
        public void setStandaloneRedis(StandaloneRedis standaloneRedis) {
            this.standaloneRedis = standaloneRedis;
        }
    }
    
    /**
     * 独立 Redis 配置
     */
    public static class StandaloneRedis {
        
        /**
         * 是否启用独立 Redis
         */
        private boolean enabled = false;
        
        /**
         * Redis 主机
         */
        private String host = "localhost";
        
        /**
         * Redis 端口
         */
        private int port = 6379;
        
        /**
         * Redis 数据库
         */
        private int database = 0;
        
        /**
         * Redis 密码
         */
        private String password;
        
        /**
         * 连接超时（毫秒）
         */
        private int timeout = 3000;
        
        /**
         * 连接池配置
         */
        private Pool pool = new Pool();
        
        public boolean isEnabled() {
            return enabled;
        }
        
        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }
        
        public String getHost() {
            return host;
        }
        
        public void setHost(String host) {
            this.host = host;
        }
        
        public int getPort() {
            return port;
        }
        
        public void setPort(int port) {
            this.port = port;
        }
        
        public int getDatabase() {
            return database;
        }
        
        public void setDatabase(int database) {
            this.database = database;
        }
        
        public String getPassword() {
            return password;
        }
        
        public void setPassword(String password) {
            this.password = password;
        }
        
        public int getTimeout() {
            return timeout;
        }
        
        public void setTimeout(int timeout) {
            this.timeout = timeout;
        }
        
        public Pool getPool() {
            return pool;
        }
        
        public void setPool(Pool pool) {
            this.pool = pool;
        }
        
        /**
         * 连接池配置
         */
        public static class Pool {
            
            /**
             * 最大连接数
             */
            private int maxActive = 8;
            
            /**
             * 最大空闲连接
             */
            private int maxIdle = 8;
            
            /**
             * 最小空闲连接
             */
            private int minIdle = 0;
            
            public int getMaxActive() {
                return maxActive;
            }
            
            public void setMaxActive(int maxActive) {
                this.maxActive = maxActive;
            }
            
            public int getMaxIdle() {
                return maxIdle;
            }
            
            public void setMaxIdle(int maxIdle) {
                this.maxIdle = maxIdle;
            }
            
            public int getMinIdle() {
                return minIdle;
            }
            
            public void setMinIdle(int minIdle) {
                this.minIdle = minIdle;
            }
        }
    }
    
    /**
     * 获取限流规则列表
     */
    public List<RateLimitRule> getRateLimitRules() {
        return rateLimitRules;
    }
    
    /**
     * 设置限流规则列表
     */
    public void setRateLimitRules(List<RateLimitRule> rateLimitRules) {
        this.rateLimitRules = rateLimitRules;
    }
    
    /**
     * YAML 限流规则配置
     */
    public static class RateLimitRule {
        
        /**
         * URL 匹配模式（Ant 风格路径）
         * 例如：/api/order/**, /api/sms/send
         */
        private String pattern;
        
        /**
         * 限流维度
         */
        private RateLimit.LimitType scope = RateLimit.LimitType.DEFAULT;
        
        /**
         * 限流算法
         */
        private RateLimit.Algorithm algorithm = RateLimit.Algorithm.TOKEN_BUCKET;
        
        /**
         * QPS 限制
         */
        private double qps = 100;
        
        /**
         * 窗口大小
         */
        private long window = 1;
        
        /**
         * 时间单位
         */
        private TimeUnit windowUnit = TimeUnit.SECONDS;
        
        /**
         * 令牌桶容量（仅令牌桶算法有效）
         */
        private long capacity = 0;
        
        /**
         * 提示消息
         */
        private String message = "请求过于频繁，请稍后再试";
        
        public String getPattern() {
            return pattern;
        }
        
        public void setPattern(String pattern) {
            this.pattern = pattern;
        }
        
        public RateLimit.LimitType getScope() {
            return scope;
        }
        
        public void setScope(RateLimit.LimitType scope) {
            this.scope = scope;
        }
        
        public RateLimit.Algorithm getAlgorithm() {
            return algorithm;
        }
        
        public void setAlgorithm(RateLimit.Algorithm algorithm) {
            this.algorithm = algorithm;
        }
        
        public double getQps() {
            return qps;
        }
        
        public void setQps(double qps) {
            this.qps = qps;
        }
        
        public long getWindow() {
            return window;
        }
        
        public void setWindow(long window) {
            this.window = window;
        }
        
        public TimeUnit getWindowUnit() {
            return windowUnit;
        }
        
        public void setWindowUnit(TimeUnit windowUnit) {
            this.windowUnit = windowUnit;
        }
        
        public long getCapacity() {
            return capacity;
        }
        
        public void setCapacity(long capacity) {
            this.capacity = capacity;
        }
        
        public String getMessage() {
            return message;
        }
        
        public void setMessage(String message) {
            this.message = message;
        }
    }
}
