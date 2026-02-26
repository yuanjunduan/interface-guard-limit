package com.xiaoming.guard.config;

import com.xiaoming.guard.aspect.*;
import com.xiaoming.guard.interceptor.RateLimitUrlInterceptor;
import com.xiaoming.guard.service.*;
import com.xiaoming.guard.spi.*;
import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 接口防护自动配置类
 */
@Configuration
@EnableConfigurationProperties(InterfaceGuardProperties.class)
@ConditionalOnProperty(prefix = "interface.guard", name = "enabled", havingValue = "true", matchIfMissing = true)
public class InterfaceGuardAutoConfiguration {
    
    @Autowired
    private InterfaceGuardProperties properties;
    
    /**
     * 限流服务 - 使用 Redisson（当 guardRedissonClient 存在时）
     */
    @Bean
    @ConditionalOnMissingBean(RateLimitService.class)
    @ConditionalOnBean(name = "guardRedissonClient")
    public RateLimitService rateLimitService(@Qualifier("guardRedissonClient") RedissonClient redissonClient) {
        return new RedissonRateLimitService(redissonClient, properties);
    }
    
    /**
     * 本地限流服务（无 Redis 时使用）
     */
    @Bean
    @ConditionalOnMissingBean(RateLimitService.class)
    public RateLimitService localRateLimitService() {
        return new LocalRateLimitService(properties);
    }
    
    /**
     * IP 检查服务
     */
    @Bean
    @ConditionalOnMissingBean(IpCheckService.class)
    public IpCheckService ipCheckService() {
        return new IpCheckService(properties);
    }
    
    /**
     * 熔断器注册表
     */
    @Bean
    @ConditionalOnMissingBean(CircuitBreakerRegistry.class)
    public CircuitBreakerRegistry circuitBreakerRegistry() {
        return new CircuitBreakerRegistry(properties);
    }
    
    /**
     * 滑动窗口限流服务
     */
    @Bean
    @ConditionalOnMissingBean(SlidingWindowRateLimitService.class)
    @ConditionalOnClass(RedissonClient.class)
    public SlidingWindowRateLimitService slidingWindowRateLimitService(
            @Qualifier("guardRedissonClient") ObjectProvider<RedissonClient> redissonClientProvider) {
        RedissonClient redissonClient = redissonClientProvider.getIfAvailable();
        if (redissonClient == null) {
            return null; // 没有 Redis 时不创建滑动窗口服务
        }
        return new SlidingWindowRateLimitService(redissonClient, properties);
    }
    
    /**
     * 限流切面
     */
    @Bean
    public RateLimitAspect rateLimitAspect(RateLimitService rateLimitService,
                                          ObjectProvider<SlidingWindowRateLimitService> slidingWindowServiceProvider) {
        return new RateLimitAspect(rateLimitService, slidingWindowServiceProvider, properties);
    }
    
    /**
     * 熔断切面
     */
    @Bean
    public CircuitBreakerAspect circuitBreakerAspect(CircuitBreakerRegistry registry) {
        return new CircuitBreakerAspect(registry, properties);
    }
    
    /**
     * IP 黑名单切面
     */
    @Bean
    public IpBlacklistAspect ipBlacklistAspect(IpCheckService ipCheckService) {
        return new IpBlacklistAspect(ipCheckService);
    }
    
    /**
     * IP 白名单切面
     */
    @Bean
    public IpWhitelistAspect ipWhitelistAspect(IpCheckService ipCheckService) {
        return new IpWhitelistAspect(ipCheckService);
    }
    
    /**
     * 限流 Key 生成器（默认）
     */
    @Bean
    @ConditionalOnMissingBean(RateLimitKeyGenerator.class)
    public RateLimitKeyGenerator rateLimitKeyGenerator() {
        return new DefaultRateLimitKeyGenerator();
    }
    
    /**
     * 限流响应处理器（默认）
     */
    @Bean
    @ConditionalOnMissingBean(RateLimitResponseHandler.class)
    public RateLimitResponseHandler rateLimitResponseHandler() {
        return new DefaultRateLimitResponseHandler();
    }
    
    /**
     * URL 限流拦截器配置
     */
    @Bean
    @ConditionalOnBean(RateLimitService.class)
    public WebMvcConfigurer rateLimitUrlInterceptorConfigurer(
            InterfaceGuardProperties properties,
            RateLimitService rateLimitService,
            ObjectProvider<SlidingWindowRateLimitService> slidingWindowServiceProvider) {
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(InterceptorRegistry registry) {
                // 只有当配置了 URL 限流规则时才注册拦截器
                if (properties.getRateLimitRules() != null && !properties.getRateLimitRules().isEmpty()) {
                    SlidingWindowRateLimitService slidingWindowService = slidingWindowServiceProvider.getIfAvailable();
                    registry.addInterceptor(new RateLimitUrlInterceptor(properties, rateLimitService, slidingWindowService))
                            .addPathPatterns("/**");
                }
            }
        };
    }
    
    /**
     * Redis 配置内部类 - 确保优先加载
     */
    @Configuration
    @ConditionalOnClass(RedissonClient.class)
    public static class GuardRedisConfig {
        
        @Autowired
        private InterfaceGuardProperties properties;
        
        /**
         * 创建 guardRedissonClient - 使用独立 Redis 配置
         */
        @Bean(name = "guardRedissonClient")
        @ConditionalOnProperty(prefix = "interface.guard.cluster.standalone-redis", name = "enabled", havingValue = "true")
        public RedissonClient guardRedissonClient() {
            InterfaceGuardProperties.StandaloneRedis standalone = properties.getCluster().getStandaloneRedis();
            if (standalone == null) {
                throw new IllegalStateException("standalone-redis 配置不存在，请检查配置");
            }
            Config config = createRedissonConfig(standalone);
            return Redisson.create(config);
        }
        
        private Config createRedissonConfig(InterfaceGuardProperties.StandaloneRedis standalone) {
            Config config = new Config();
            String address = String.format("redis://%s:%d", standalone.getHost(), standalone.getPort());
            
            config.useSingleServer()
                .setAddress(address)
                .setDatabase(standalone.getDatabase())
                .setTimeout(standalone.getTimeout());
            
            if (standalone.getPassword() != null && !standalone.getPassword().isEmpty()) {
                config.useSingleServer().setPassword(standalone.getPassword());
            }
            
            // 连接池配置
            config.useSingleServer()
                .setConnectionPoolSize(standalone.getPool().getMaxActive())
                .setConnectionMinimumIdleSize(standalone.getPool().getMinIdle());
            
            return config;
        }
    }
}
