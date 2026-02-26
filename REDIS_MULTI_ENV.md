# Interface Guard 多环境 Redis 支持

## 概述

interface-guard 支持多种 Redis 配置方式，适应不同的项目架构需求：

1. **使用 Spring 默认 Redis**（默认）- 与业务共用 Redis
2. **使用独立配置的 Redis** - 限流专用 Redis，避免影响业务
3. **使用指定的 RedisTemplate** - 灵活选择已配置的 Redis 实例

---

## 配置方式

### 方式一：使用 Spring 默认 Redis（推荐简单项目）

不配置 `standalone-redis`，自动使用 Spring 的 Redis 连接。

```yaml
spring:
  redis:
    host: localhost
    port: 6379
    database: 0

interface:
  guard:
    enabled: true
    cluster:
      enabled: true
```

**特点：**
- 简单方便，无需额外配置
- 与业务共用 Redis 连接
- 适合中小型项目

---

### 方式二：使用独立配置的 Redis（推荐生产环境）

为 interface-guard 配置独立的 Redis 连接，避免限流操作影响业务 Redis。

```yaml
# 业务 Redis
spring:
  redis:
    host: 192.168.1.10
    port: 6379
    database: 0

# Interface Guard 独立 Redis
interface:
  guard:
    enabled: true
    cluster:
      enabled: true
      standalone-redis:
        enabled: true
        host: 192.168.1.11
        port: 6379
        database: 1
        password: your-password
        timeout: 3000
        pool:
          max-active: 16
          max-idle: 8
          min-idle: 2
```

**配置参数说明：**

| 参数 | 类型 | 默认值 | 说明 |
|------|------|--------|------|
| `enabled` | boolean | false | 是否启用独立 Redis |
| `host` | String | localhost | Redis 主机地址 |
| `port` | int | 6379 | Redis 端口 |
| `database` | int | 0 | Redis 数据库索引 |
| `password` | String | null | Redis 密码（可选） |
| `timeout` | int | 3000 | 连接超时时间（毫秒） |
| `pool.max-active` | int | 8 | 最大连接数 |
| `pool.max-idle` | int | 8 | 最大空闲连接数 |
| `pool.min-idle` | int | 0 | 最小空闲连接数 |

**特点：**
- 限流与业务 Redis 完全隔离
- 避免限流操作影响业务性能
- 可独立监控和扩容
- 适合高并发生产环境

---

### 方式三：使用指定的 RedisTemplate（高级用法）

通过 `redis-template` 配置指定使用哪个已配置的 Redis 实例。

```yaml
interface:
  guard:
    enabled: true
    cluster:
      enabled: true
      redis-template: "cache"  # 使用名为 cacheRedisTemplate 的 Bean
```

**Java 配置示例：**

```java
@Configuration
public class RedisConfig {
    
    @Bean(name = "cacheRedisTemplate")
    public StringRedisTemplate cacheRedisTemplate() {
        // 自定义 Redis 配置
        RedisStandaloneConfiguration config = new RedisStandaloneConfiguration();
        config.setHostName("192.168.1.20");
        config.setPort(6379);
        
        LettuceConnectionFactory factory = new LettuceConnectionFactory(config);
        factory.afterPropertiesSet();
        
        return new StringRedisTemplate(factory);
    }
}
```

**特点：**
- 灵活选择已有的 Redis 配置
- 支持多 Redis 环境
- 适合复杂微服务架构

---

## 配置优先级

当多种配置同时存在时，优先级如下：

1. **独立 Redis 配置** (`standalone-redis.enabled=true`) - 最高优先级
2. **指定的 RedisTemplate** (`redis-template`)
3. **Spring 默认 Redis** - 最低优先级

---

## 典型场景配置

### 场景一：开发环境（简单配置）

```yaml
spring:
  redis:
    host: localhost
    port: 6379

interface:
  guard:
    enabled: true
    cluster:
      enabled: true
```

### 场景二：测试环境（独立 Redis）

```yaml
spring:
  redis:
    host: 192.168.1.10
    port: 6379

interface:
  guard:
    enabled: true
    cluster:
      enabled: true
      standalone-redis:
        enabled: true
        host: 192.168.1.11
        port: 6379
        database: 2
```

### 场景三：生产环境（高可用配置）

```yaml
# 业务 Redis - 主从架构
spring:
  redis:
    sentinel:
      master: mymaster
      nodes: 192.168.1.10:26379,192.168.1.11:26379,192.168.1.12:26379
    password: business-redis-password

# Interface Guard 独立 Redis - 单机高性能
interface:
  guard:
    enabled: true
    cluster:
      enabled: true
      standalone-redis:
        enabled: true
        host: 192.168.1.20
        port: 6379
        database: 0
        password: guard-redis-password
        timeout: 5000
        pool:
          max-active: 32
          max-idle: 16
          min-idle: 8
```

### 场景四：微服务多 Redis 环境

```yaml
# 服务使用多个 Redis：session、cache、guard
interface:
  guard:
    enabled: true
    cluster:
      enabled: true
      redis-template: "guardRedisTemplate"  # 使用专门的 guard Redis
```

```java
@Configuration
public class MultiRedisConfig {
    
    // Session Redis
    @Bean(name = "sessionRedisTemplate")
    public StringRedisTemplate sessionRedisTemplate() {
        // ... 配置
    }
    
    // Cache Redis
    @Bean(name = "cacheRedisTemplate")
    public StringRedisTemplate cacheRedisTemplate() {
        // ... 配置
    }
    
    // Guard Redis - 专门用于限流
    @Bean(name = "guardRedisTemplate")
    public StringRedisTemplate guardRedisTemplate() {
        RedisStandaloneConfiguration config = new RedisStandaloneConfiguration();
        config.setHostName("redis-guard.internal");
        config.setPort(6379);
        config.setDatabase(0);
        
        LettuceConnectionFactory factory = new LettuceConnectionFactory(config);
        factory.afterPropertiesSet();
        
        return new StringRedisTemplate(factory);
    }
}
```

---

## 故障转移与降级

无论使用哪种 Redis 配置，interface-guard 都支持自动故障转移：

```yaml
interface:
  guard:
    enabled: true
    cluster:
      enabled: true
      standalone-redis:
        enabled: true
        host: 192.168.1.11
        port: 6379
    # 降级配置
    rate-limit-fallback:
      enabled: true           # Redis 故障时启用本地限流
      fallback-qps: 100       # 降级后的 QPS
      log-fallback: true      # 记录降级日志
```

当 Redis 不可用时，自动降级为本地内存限流（Guava RateLimiter），保证服务可用性。

---

## 监控与运维

### 独立 Redis 监控

使用独立 Redis 时，建议单独监控：

```yaml
# 监控配置
management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics
  endpoint:
    health:
      show-details: always
```

### Redis 连接检查

interface-guard 内置 Redis 健康检查，支持指数退避：

- 初始检查间隔：5 秒
- 最大检查间隔：5 分钟
- 退避倍数：2 倍

---

## 最佳实践

| 场景 | 推荐方式 | 理由 |
|------|----------|------|
| 开发/测试环境 | Spring 默认 Redis | 简单方便 |
| 小型生产环境 | Spring 默认 Redis | 资源有限 |
| 中大型生产环境 | 独立 Redis | 性能隔离 |
| 高并发场景 | 独立 Redis + 连接池优化 | 避免影响业务 |
| 多 Redis 环境 | 指定 RedisTemplate | 灵活配置 |
| 金融/敏感业务 | 独立 Redis + 密码认证 | 安全隔离 |

---

## 常见问题

### Q1: 独立 Redis 和业务 Redis 可以用同一个实例吗？

可以，但不推荐。建议至少使用不同的 database 索引：

```yaml
interface:
  guard:
    cluster:
      standalone-redis:
        enabled: true
        host: localhost
        port: 6379
        database: 1  # 使用 database 1，业务用 database 0
```

### Q2: 如何验证正在使用哪个 Redis？

查看启动日志：

```
# 独立 Redis
[InterfaceGuard] 使用独立 Redis 配置: 192.168.1.11:6379

# 默认 Redis
[InterfaceGuard] 使用 Spring 默认 Redis 配置
```

### Q3: Redis 密码有特殊字符怎么办？

使用引号包裹，或进行 URL 编码：

```yaml
interface:
  guard:
    cluster:
      standalone-redis:
        password: "p@ssw0rd#123"
```
