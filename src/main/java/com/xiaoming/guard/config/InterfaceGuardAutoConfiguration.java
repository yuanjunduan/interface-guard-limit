package com.xiaoming.guard.config;

import com.xiaoming.guard.aspect.*;
import com.xiaoming.guard.interceptor.RateLimitUrlInterceptor;
import com.xiaoming.guard.service.*;
import com.xiaoming.guard.spi.*;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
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
     * 限流服务
     */
    @Bean
    @ConditionalOnMissingBean(RateLimitService.class)
    @ConditionalOnClass(RedissonClient.class)
    public RateLimitService rateLimitService(@Qualifier("guardRedissonClient") RedissonClient redissonClient) {
        return new RedissonRateLimitService(redissonClient, properties);
    }
    
    /**
     * 本地限流服务（Redis 不可用时降级）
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
    public SlidingWindowRateLimitService slidingWindowRateLimitService(@Qualifier("guardRedissonClient") RedissonClient redissonClient) {
        return new SlidingWindowRateLimitService(redissonClient, properties);
    }
    
    /**
     * 限流切面
     */
    @Bean
    public RateLimitAspect rateLimitAspect(RateLimitService rateLimitService,
                                          SlidingWindowRateLimitService slidingWindowRateLimitService) {
        return new RateLimitAspect(rateLimitService, slidingWindowRateLimitService, properties);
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
    @ConditionalOnClass(RedissonClient.class)
    public WebMvcConfigurer rateLimitUrlInterceptorConfigurer(
            InterfaceGuardProperties properties,
            RateLimitService rateLimitService,
            SlidingWindowRateLimitService slidingWindowService) {
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(InterceptorRegistry registry) {
                // 只有当配置了 URL 限流规则时才注册拦截器
                if (properties.getRateLimitRules() != null && !properties.getRateLimitRules().isEmpty()) {
                    registry.addInterceptor(new RateLimitUrlInterceptor(properties, rateLimitService, slidingWindowService))
                            .addPathPatterns("/**");
                }
            }
        };
    }
    
    /**
     * 多环境 Redis 配置
     */
    @Configuration
    @ConditionalOnClass(RedissonClient.class)
    public static class GuardRedisConfig extends GuardRedisConfiguration {
    }
}
