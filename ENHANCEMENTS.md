# Interface Guard 增强功能总结

## 已完成增强

### 1. 滑动窗口限流算法

**新增文件：**
- `SlidingWindowRateLimitService.java` - 滑动窗口限流服务

**实现原理：**
- 基于 Redis ZSET (Sorted Set) 存储请求时间戳
- 使用 Lua 脚本保证原子性操作
- Redis 不可用时降级为本地内存实现

**Lua 脚本逻辑：**
```lua
-- 清理过期记录
redis.call('zremrangeByScore', key, 0, start)
-- 统计当前窗口内请求数
local current = redis.call('zcard', key)
-- 判断是否允许通过
if current < limit then
    redis.call('zadd', key, now, member)
    return 1  -- 允许
else
    return 0  -- 拒绝
end
```

**使用方式：**

```java
// 滑动窗口：每分钟最多 100 个请求
@RateLimit(
    algorithm = RateLimit.Algorithm.SLIDING_WINDOW,
    qps = 100,
    window = 1,
    windowUnit = TimeUnit.MINUTES
)
@GetMapping("/api/order")
public Result createOrder() {
    return Result.ok();
}
```

**算法对比：**

| 特性 | 令牌桶 (Token Bucket) | 滑动窗口 (Sliding Window) |
|------|----------------------|--------------------------|
| 突发流量 | 允许 | 不允许 |
| 精度 | 较均衡 | 更精确 |
| 适用场景 | 允许突发的接口 | 严格限流的接口 |
| 实现复杂度 | 简单 | 较复杂 |

---

### 2. 时间单位配置

**修改文件：**
- `RateLimit.java` - 新增属性

**新增属性：**

| 属性 | 类型 | 默认值 | 说明 |
|------|------|--------|------|
| `algorithm` | Algorithm | TOKEN_BUCKET | 限流算法 |
| `window` | long | 1 | 窗口大小 |
| `windowUnit` | TimeUnit | SECONDS | 时间单位 |
| `capacity` | long | 0 | 令牌桶容量 |

**使用方式：**

```java
// 每分钟 100 个请求（滑动窗口）
@RateLimit(
    algorithm = RateLimit.Algorithm.SLIDING_WINDOW,
    qps = 100,
    window = 1,
    windowUnit = TimeUnit.MINUTES
)

// 每小时 1000 个请求
@RateLimit(
    qps = 1000,
    window = 1,
    windowUnit = TimeUnit.HOURS
)

// 令牌桶：容量 200，每秒补充 100
@RateLimit(
    algorithm = RateLimit.Algorithm.TOKEN_BUCKET,
    qps = 100,
    capacity = 200
)
```

---

### 3. YAML 配置方式（无注解限流）

**新增文件：**
- `RateLimitRuleProperties.java` - YAML 配置属性类
- `RateLimitUrlInterceptor.java` - URL 限流拦截器

**特性：**
- 无需在代码中添加注解
- 通过 YAML 配置即可实现限流
- 支持 Ant 风格路径匹配
- 支持所有限流维度和算法

**配置示例：**

```yaml
interface:
  guard:
    rate-limit-rules:
      # 短信发送接口：每 IP 每分钟 1 次
      - pattern: /api/sms/send
        qps: 1
        window: 1
        window-unit: minutes
        scope: ip
        message: "短信发送过于频繁，请稍后再试"
      
      # 秒杀接口：全局每秒 100 个，令牌桶算法
      - pattern: /api/seckill/**
        qps: 100
        capacity: 200
        algorithm: token_bucket
        scope: global
      
      # 下载接口：每用户每小时 10 次
      - pattern: /api/download/**
        qps: 10
        window: 1
        window-unit: hours
        scope: user
```

**配置参数说明：**

| 参数 | 类型 | 默认值 | 说明 |
|------|------|--------|------|
| `pattern` | String | 必填 | URL 匹配模式（Ant 风格） |
| `scope` | LimitType | DEFAULT | 限流维度 |
| `algorithm` | Algorithm | TOKEN_BUCKET | 限流算法 |
| `qps` | double | 100 | QPS 限制 |
| `window` | long | 1 | 窗口大小 |
| `window-unit` | TimeUnit | SECONDS | 时间单位 |
| `capacity` | long | 0 | 令牌桶容量 |
| `message` | String | "请求过于频繁" | 提示消息 |

**路径匹配示例：**

| 模式 | 说明 | 匹配示例 |
|------|------|----------|
| `/api/sms/send` | 精确匹配 | `/api/sms/send` |
| `/api/order/**` | 匹配子路径 | `/api/order/create`, `/api/order/list` |
| `/api/*/status` | 单层通配 | `/api/order/status`, `/api/user/status` |
| `/api/**/export` | 多层通配 | `/api/order/export`, `/api/order/1/export` |

---

## 使用方式对比

### 注解方式（推荐用于业务代码）

```java
@RestController
public class OrderController {
    
    @RateLimit(
        algorithm = RateLimit.Algorithm.SLIDING_WINDOW,
        qps = 100,
        window = 1,
        windowUnit = TimeUnit.MINUTES,
        limitType = RateLimit.LimitType.USER
    )
    @PostMapping("/api/order")
    public Result createOrder() {
        return Result.ok();
    }
}
```

**优点：**
- 与代码紧密结合，易于理解
- 支持方法级别的精细控制
- 支持降级方法

**缺点：**
- 需要修改代码
- 重新部署才能生效

---

### YAML 配置方式（推荐用于运维配置）

```yaml
interface:
  guard:
    rate-limit-rules:
      - pattern: /api/order
        qps: 100
        window: 1
        window-unit: minutes
        scope: user
```

**优点：**
- 无需修改代码
- 动态生效（配合配置中心）
- 适合运维人员管理

**缺点：**
- 粒度较粗（URL 级别）
- 不支持降级方法

---

## 最佳实践建议

### 1. 算法选择

| 场景 | 推荐算法 | 配置示例 |
|------|----------|----------|
| 严格限流（不允许突发） | 滑动窗口 | `@RateLimit(algorithm = SLIDING_WINDOW, qps = 10)` |
| 允许突发（更均衡） | 令牌桶 | `@RateLimit(algorithm = TOKEN_BUCKET, qps = 100, capacity = 200)` |
| 秒杀/抢购 | 滑动窗口 | 防止突发流量压垮系统 |
| 普通 API | 令牌桶 | 更好的用户体验 |

### 2. 配置方式选择

| 场景 | 推荐方式 | 说明 |
|------|----------|------|
| 业务核心接口 | 注解方式 | 需要降级逻辑，与业务紧密结合 |
| 公共 API | YAML 配置 | 统一管控，动态调整 |
| 临时限流 | YAML 配置 | 快速生效，无需发版 |
| 复杂业务逻辑 | 注解方式 | 支持降级方法和自定义逻辑 |

### 3. 时间单位选择

| 场景 | 推荐配置 | 说明 |
|------|----------|------|
| 高频接口 | `window = 1, windowUnit = SECONDS` | 秒级限流 |
| 普通接口 | `window = 1, windowUnit = MINUTES` | 分钟级限流 |
| 低频接口 | `window = 1, windowUnit = HOURS` | 小时级限流 |
| 严格接口 | `window = 1, windowUnit = DAYS` | 天级限流 |

---

## 完整配置示例

```yaml
interface:
  guard:
    # 总开关
    enabled: true
    
    # 全局 QPS 限制
    global-qps: 1000
    
    # Redis Key 前缀
    redis-key-prefix: "guard:"
    
    # 全局 IP 黑名单
    blacklist:
      - "192.168.1.200"
    
    # 熔断配置
    circuit-breaker:
      enabled: true
      failure-rate-threshold: 50
      wait-duration-in-open-state: 60000
    
    # 限流降级配置
    rate-limit-fallback:
      enabled: true
      fallback-qps: 100
      log-fallback: true
    
    # YAML 限流规则（无注解方式）
    rate-limit-rules:
      # 短信接口：每 IP 每分钟 1 次
      - pattern: /api/sms/send
        qps: 1
        window: 1
        window-unit: minutes
        scope: ip
        message: "短信发送过于频繁"
      
      # 秒杀接口：全局令牌桶
      - pattern: /api/seckill/**
        qps: 100
        capacity: 200
        algorithm: token_bucket
        scope: global
      
      # 下载接口：每用户每小时 10 次
      - pattern: /api/download/**
        qps: 10
        window: 1
        window-unit: hours
        scope: user
    
    # 集群配置
    cluster:
      enabled: false
      circuit-breaker-redis: false
      ip-list-redis: false
```

---

## 待实现功能

### 1. Actuator 监控端点

**计划实现：**
- `GET /actuator/interfaceGuard` - 查看限流/熔断统计
- 实时 QPS、拒绝率、熔断状态等指标

**预期响应：**
```json
{
  "rateLimit": {
    "totalRequests": 10000,
    "totalPasses": 9500,
    "totalBlocks": 500,
    "blockRate": "5.00%",
    "topBlockedApis": {
      "/api/sms/send": 200,
      "/api/login": 150
    }
  },
  "circuitBreaker": {
    "totalCircuits": 5,
    "openCircuits": 1,
    "halfOpenCircuits": 0,
    "closedCircuits": 4
  }
}
```

### 2. 扩展接口

**计划实现：**
- `RateLimitKeyGenerator` - 自定义限流 Key 生成
- `RateLimitResponseHandler` - 自定义限流响应

**预期使用方式：**
```java
@Bean
public RateLimitKeyGenerator myKeyGenerator() {
    return (request, rateLimit) -> {
        return request.getRequestURI() + ":" + getUserId();
    };
}

@Bean
public RateLimitResponseHandler myResponseHandler() {
    return (request, response, message) -> {
        response.setStatus(429);
        response.getWriter().write("{\"code\":429,\"msg\":\"" + message + "\"}");
    };
}
```
