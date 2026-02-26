package com.xiaoming.guard.config;

import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;

/**
 * 多环境 Redis 配置支持
 * 支持以下方式配置 Redis：
 * 1. 使用 Spring 默认 Redis（默认）
 * 2. 使用指定的 RedisTemplate（通过 redisTemplate 配置）
 * 3. 使用独立配置的 Redis（通过 standalone-redis 配置）
 */
@Configuration
@ConditionalOnProperty(prefix = "interface.guard.cluster", name = "enabled", havingValue = "true")
public class GuardRedisConfiguration {
    
    /**
     * 使用独立 Redis 配置创建 RedissonClient
     */
    @Bean(name = "guardRedissonClient")
    @ConditionalOnProperty(prefix = "interface.guard.cluster.standalone-redis", name = "enabled", havingValue = "true")
    public RedissonClient guardRedissonClient(InterfaceGuardProperties properties) {
        Config config = createRedissonConfig(properties);
        return Redisson.create(config);
    }
    
    /**
     * 使用独立 Redis 配置创建 RedisConnectionFactory
     */
    @Bean(name = "guardRedisConnectionFactory")
    @ConditionalOnProperty(prefix = "interface.guard.cluster.standalone-redis", name = "enabled", havingValue = "true")
    public RedisConnectionFactory guardStandaloneRedisConnectionFactory(InterfaceGuardProperties properties) {
        InterfaceGuardProperties.StandaloneRedis standalone = properties.getCluster().getStandaloneRedis();
        
        RedisStandaloneConfiguration config = new RedisStandaloneConfiguration();
        config.setHostName(standalone.getHost());
        config.setPort(standalone.getPort());
        config.setDatabase(standalone.getDatabase());
        if (standalone.getPassword() != null && !standalone.getPassword().isEmpty()) {
            config.setPassword(standalone.getPassword());
        }
        
        LettuceClientConfiguration clientConfig = LettuceClientConfiguration.builder()
            .commandTimeout(Duration.ofMillis(standalone.getTimeout()))
            .build();
        
        return new LettuceConnectionFactory(config, clientConfig);
    }
    
    /**
     * 使用独立 Redis 配置创建 RedisTemplate
     */
    @Bean(name = "guardRedisTemplate")
    @ConditionalOnProperty(prefix = "interface.guard.cluster.standalone-redis", name = "enabled", havingValue = "true")
    public StringRedisTemplate guardStandaloneRedisTemplate(
            @Qualifier("guardRedisConnectionFactory") RedisConnectionFactory connectionFactory) {
        return new StringRedisTemplate(connectionFactory);
    }
    
    /**
     * 默认使用 Spring 的 RedissonClient
     * 使用 ObjectProvider 避免 Bean 名称不匹配问题
     */
    @Bean(name = "guardRedissonClient")
    @ConditionalOnMissingBean(name = "guardRedissonClient")
    @ConditionalOnBean(RedissonClient.class)
    public RedissonClient defaultRedissonClient(org.springframework.beans.factory.ObjectProvider<RedissonClient> redissonClientProvider) {
        return redissonClientProvider.getIfAvailable();
    }
    
    /**
     * 默认使用 Spring 的 RedisConnectionFactory
     * 使用 ObjectProvider 避免 Bean 名称不匹配问题
     */
    @Bean(name = "guardRedisConnectionFactory")
    @ConditionalOnMissingBean(name = "guardRedisConnectionFactory")
    @ConditionalOnBean(RedisConnectionFactory.class)
    public RedisConnectionFactory defaultRedisConnectionFactory(
            org.springframework.beans.factory.ObjectProvider<RedisConnectionFactory> connectionFactoryProvider) {
        return connectionFactoryProvider.getIfAvailable();
    }
    
    /**
     * 默认使用 Spring 的 RedisTemplate
     */
    @Bean(name = "guardRedisTemplate")
    @ConditionalOnMissingBean(name = "guardRedisTemplate")
    @ConditionalOnBean(RedisConnectionFactory.class)
    public StringRedisTemplate defaultRedisTemplate(
            @Qualifier("guardRedisConnectionFactory") RedisConnectionFactory connectionFactory) {
        return new StringRedisTemplate(connectionFactory);
    }
    
    /**
     * 根据配置创建 Redisson 配置
     */
    private Config createRedissonConfig(InterfaceGuardProperties properties) {
        InterfaceGuardProperties.StandaloneRedis standalone = properties.getCluster().getStandaloneRedis();
        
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
