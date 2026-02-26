# Interface Guard - 接口防护组件

基于 SpringBoot Starter 开发的接口防护组件，提供限流、熔断、降级、IP黑白名单等防护功能，采用 AOP 切面实现无侵入式集成。

---

## 目录

1. [功能特性](#功能特性)
2. [快速开始](#快速开始)
3. [项目结构](#项目结构)
4. [注解详解](#注解详解)
5. [限流使用方式](#限流使用方式)
6. [熔断使用方式](#熔断使用方式)
7. [IP黑白名单使用方式](#ip黑白名单使用方式)
8. [配置参数](#配置参数)
9. [高级特性](#高级特性)
10. [集群部署](#集群部署)

---

## 功能特性

| 功能 | 说明 | 适用场景 |
|------|------|----------|
| **限流** | 支持多种维度的流量控制 | 防止突发流量、保护系统资源 |
| **熔断** | 失败率达标自动熔断，支持降级 | 防止雪崩效应、快速失败 |
| **降级** | 熔断后执行备用逻辑 | 保证服务可用性 |
| **IP黑名单** | 拦截指定IP访问 | 封禁恶意IP |
| **IP白名单** | 仅允许指定IP访问 | 内部接口保护 |
| **自动降级** | Redis异常时自动切换本地限流 | 高可用保障 |

---

## 快速开始

### 1. 安装组件

```bash
cd interface-guard
mvn clean install
```

### 2. 引入依赖

```xml
<dependency>
    <groupId>com.xiaoming</groupId>
    <artifactId>interface-guard-spring-boot-starter</artifactId>
    <version>1.0.0</version>
</dependency>
```

### 3. 添加配置

```yaml
interface:
  guard:
    enabled: true
```

### 4. 使用注解

```java
@RestController
public class OrderController {
    
    @RateLimit(qps = 10)
    @GetMapping("/orders")
    public List<Order> list() {
        return orderService.list();
    }
}
```

### 5. 查看示例项目

```bash
cd interface-guard-example
mvn spring-boot:run
```

访问 API 文档：http://localhost:8080/doc.html

---

## 示例项目接口列表

### 限流维度演示

| 接口 | 限流类型 | 说明 |
|------|----------|------|
| `GET /api/rate-limit/dimension/default` | 全局限流 | 所有请求共享计数器 |
| `GET /api/rate-limit/dimension/ip` | IP限流 | 每个 IP 独立计数 |
| `GET /api/rate-limit/dimension/user` | 用户限流 | 每个用户独立计数 |
| `GET /api/rate-limit/dimension/api` | 接口限流 | 按接口路径限流 |

### 限流算法演示

| 接口 | 算法 | 说明 |
|------|------|------|
| `GET /api/rate-limit/algorithm/token-bucket` | 令牌桶 | 容量 50，允许突发 |
| `GET /api/rate-limit/algorithm/sliding-window` | 滑动窗口 | 每分钟 100，精确限流 |

### 时间单位演示

| 接口 | 时间单位 | 说明 |
|------|----------|------|
| `GET /api/rate-limit/time-unit/second` | 秒 | 每秒 5 个 |
| `GET /api/rate-limit/time-unit/minute` | 分钟 | 每分钟 100 个 |
| `GET /api/rate-limit/time-unit/hour` | 小时 | 每小时 1000 个 |

### 业务场景演示

| 接口 | 场景 | 配置 |
|------|------|------|
| `POST /api/rate-limit/scenario/sms` | 短信发送 | 滑动窗口 + IP + 每分钟 1 次 |
| `POST /api/rate-limit/scenario/seckill` | 秒杀 | 令牌桶 + 全局 + 容量 200 |
| `GET /api/rate-limit/scenario/download` | 文件下载 | 用户维度 + 每小时 10 次 |
| `GET /api/rate-limit/scenario/search` | 搜索 | 接口维度 + 每秒 50 次 |

### YAML 配置演示（无注解）

| 接口 | 配置方式 | 说明 |
|------|----------|------|
| `POST /api/yaml/sms/send` | YAML | 每 IP 每分钟 1 次 |
| `POST /api/yaml/login` | YAML | 滑动窗口 + 每 IP 每分钟 5 次 |
| `POST /api/yaml/upload` | YAML | 每用户每小时 10 次 |

---

## 项目结构

```
interface-guard/
├── pom.xml
└── src/main/java/com/example/guard/
    ├── annotation/                    # 注解定义
    │   ├── RateLimit.java             # 限流注解
    │   ├── CircuitBreaker.java        # 熔断注解
    │   ├── IpBlacklist.java           # IP黑名单注解
    │   └── IpWhitelist.java           # IP白名单注解
    ├── aspect/                        # AOP切面（按执行顺序）
    │   ├── IpWhitelistAspect.java     # @Order(1) IP白名单
    │   ├── IpBlacklistAspect.java     # @Order(2) IP黑名单
    │   ├── RateLimitAspect.java       # @Order(3) 限流
    │   └── CircuitBreakerAspect.java  # @Order(4) 熔断
    ├── config/                        # 配置类
    │   ├── InterfaceGuardProperties.java
    │   └── InterfaceGuardAutoConfiguration.java
    ├── handler/                       # 异常处理
    │   └── GlobalExceptionHandler.java
    └── service/                       # 服务层
        ├── RateLimitService.java
        ├── RedissonRateLimitService.java    # Redis分布式限流
        ├── LocalRateLimitService.java       # 本地内存限流
        ├── IpCheckService.java
        └── CircuitBreakerRegistry.java
```

---

## 注解详解

### @RateLimit - 限流注解

```java
@Target(ElementType.METHOD)
public @interface RateLimit {
    
    /** 限流维度：DEFAULT(全局)、IP、USER、API、CUSTOM */
    LimitType limitType() default LimitType.DEFAULT;
    
    /** 每秒请求数 */
    double qps() default 100;
    
    /** 等待时间（秒），超过则拒绝 */
    long timeout() default 0;
    
    /** 限流提示消息 */
    String message() default "系统繁忙，请稍后再试";
}
```

### @CircuitBreaker - 熔断注解

```java
@Target(ElementType.METHOD)
public @interface CircuitBreaker {
    
    /** 熔断器名称 */
    String name() default "";
    
    /** 失败率阈值（百分比） */
    int failureRateThreshold() default 50;
    
    /** 熔断持续时间（毫秒） */
    long waitDurationInOpenState() default 60000;
    
    /** 滑动窗口大小 */
    int slidingWindowSize() default 100;
    
    /** 最小调用次数 */
    int minimumNumberOfCalls() default 10;
    
    /** 降级方法名 */
    String fallbackMethod() default "";
    
    /** 熔断提示消息 */
    String message() default "服务暂时不可用，请稍后再试";
}
```

### @IpBlacklist / @IpWhitelist - IP名单注解

```java
@Target({ElementType.METHOD, ElementType.TYPE})
public @interface IpBlacklist {
    /** IP列表 */
    String[] value() default {};
    
    /** 拒绝提示消息 */
    String message() default "您的 IP 已被限制访问";
}
```

---

## 限流使用方式

### 方式一：全局限流（默认）

所有请求共享同一个限流计数器。

```java
/**
 * 全局限流：所有请求每秒最多 10 个
 */
@RateLimit(qps = 10)
@GetMapping("/api/public")
public Result publicApi() {
    return Result.ok();
}
```

### 方式二：按 IP 限流

每个 IP 地址有独立的限流计数器，适合防止单 IP 恶意刷接口。

```java
/**
 * IP限流：每个 IP 每秒最多 5 个请求
 */
@RateLimit(limitType = RateLimit.LimitType.IP, qps = 5)
@GetMapping("/api/download")
public Result download() {
    return Result.ok();
}
```

### 方式三：按用户限流

每个用户有独立的限流计数器，需要配合登录认证使用。

```java
/**
 * 用户限流：每个用户每秒最多 20 个请求
 * 从请求头 X-User-Id 获取用户标识
 */
@RateLimit(limitType = RateLimit.LimitType.USER, qps = 20)
@GetMapping("/api/user/action")
public Result userAction() {
    return Result.ok();
}
```

### 方式四：按接口限流

每个接口路径有独立的限流计数器。

```java
/**
 * 接口限流：该接口每秒最多 50 个请求
 */
@RateLimit(limitType = RateLimit.LimitType.API, qps = 50)
@GetMapping("/api/search")
public Result search() {
    return Result.ok();
}
```

### 方式五：自定义限流 Key

通过自定义 Key 实现更灵活的限流策略（如按用户+接口组合限流）。

```java
/**
 * 自定义限流：按用户ID + 接口组合限流
 */
@RateLimit(limitType = RateLimit.LimitType.CUSTOM, qps = 10)
@GetMapping("/api/custom")
public Result custom(HttpServletRequest request) {
    // 自定义 Key 可在 RateLimitService 中扩展
    return Result.ok();
}
```

### 方式六：带等待时间的限流

设置等待时间，在指定时间内尝试获取令牌。

```java
/**
 * 带等待的限流：每秒 10 个，最多等待 2 秒
 */
@RateLimit(qps = 10, timeout = 2, message = "当前请求过多，请稍后再试")
@GetMapping("/api/queue")
public Result queue() {
    return Result.ok();
}
```

### 方式七：组合限流

多个限流注解叠加使用，满足最严格的限制。

```java
/**
 * 组合限流：全局每秒 100 + 每个 IP 每秒 5
 */
@RateLimit(limitType = RateLimit.LimitType.DEFAULT, qps = 100)
@RateLimit(limitType = RateLimit.LimitType.IP, qps = 5)
@GetMapping("/api/combined")
public Result combined() {
    return Result.ok();
}
```

---

## 熔断使用方式

### 基础熔断

```java
/**
 * 基础熔断：失败率超过 50% 触发熔断，持续 30 秒
 */
@CircuitBreaker(
    name = "order-service",
    failureRateThreshold = 50,
    waitDurationInOpenState = 30000
)
@GetMapping("/order/{id}")
public Order getOrder(@PathVariable Long id) {
    return orderService.getById(id);
}
```

### 带降级的熔断

```java
/**
 * 带降级的熔断：熔断后返回缓存数据
 */
@CircuitBreaker(
    name = "order-service",
    failureRateThreshold = 50,
    waitDurationInOpenState = 30000,
    fallbackMethod = "getOrderFallback"
)
@GetMapping("/order/{id}")
public Order getOrder(@PathVariable Long id) {
    return orderService.getById(id);
}

/**
 * 降级方法：参数和返回值需与原方法一致
 */
public Order getOrderFallback(Long id) {
    // 返回缓存数据或默认值
    return Order.builder()
        .id(id)
        .status("UNKNOWN")
        .build();
}
```

### 精细化熔断配置

```java
/**
 * 精细化熔断配置
 */
@CircuitBreaker(
    name = "payment-service",
    failureRateThreshold = 60,           // 失败率 60% 触发
    slidingWindowSize = 50,              // 统计最近 50 次调用
    minimumNumberOfCalls = 10,           // 至少 10 次调用才开始统计
    waitDurationInOpenState = 60000,     // 熔断持续 60 秒
    fallbackMethod = "paymentFallback",
    message = "支付服务暂时不可用"
)
@PostMapping("/payment")
public Result payment(@RequestBody PaymentDTO dto) {
    return paymentService.pay(dto);
}
```

### 业务异常 vs 系统异常

熔断器会区分业务异常和系统异常：**业务异常不计入熔断统计**。

**业务异常（直接抛出，不计入熔断）：**
- `IllegalArgumentException` - 参数错误
- `ValidationException` - 校验失败
- `NotFoundException` - 资源不存在
- `ForbiddenException` - 权限不足

**系统异常（计入熔断，触发降级）：**
- `IOException` - 网络异常
- `SQLException` - 数据库异常
- `TimeoutException` - 超时异常
- `RuntimeException` - 其他运行时异常

---

## IP黑白名单使用方式

### 注解方式 - 黑名单

```java
/**
 * 黑名单：拦截指定 IP
 */
@IpBlacklist({"192.168.1.100", "10.0.0.50"})
@GetMapping("/admin/config")
public Result adminConfig() {
    return Result.ok();
}

/**
 * 黑名单：自定义提示消息
 */
@IpBlacklist(
    value = {"192.168.1.100"},
    message = "您的 IP 已被系统封禁，请联系管理员"
)
@GetMapping("/sensitive")
public Result sensitive() {
    return Result.ok();
}
```

### 注解方式 - 白名单

```java
/**
 * 白名单：仅允许指定 IP 访问
 */
@IpWhitelist({"127.0.0.1", "192.168.1.1", "10.0.0.1"})
@GetMapping("/internal/health")
public Result internalHealth() {
    return Result.ok();
}
```

### 全局配置方式

```yaml
interface:
  guard:
    # 全局黑名单（所有接口生效）
    blacklist:
      - "192.168.1.200"
      - "10.0.0.100"
    # 全局白名单（配合 cluster.ip-list-redis 可实现动态更新）
    whitelist: []
```

### 类级别注解

```java
/**
 * 类级别白名单：该 Controller 所有接口只允许内网访问
 */
@RestController
@RequestMapping("/internal")
@IpWhitelist({"127.0.0.1", "192.168.0.0/16", "10.0.0.0/8"})
public class InternalController {
    // 所有方法都受白名单保护
}
```

---

## 配置参数

### 完整配置示例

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
      - "10.0.0.100"
    
    # 全局 IP 白名单
    whitelist: []
    
    # 熔断配置
    circuit-breaker:
      enabled: true
      failure-rate-threshold: 50
      wait-duration-in-open-state: 60000
      sliding-window-size: 100
      minimum-number-of-calls: 10
    
    # 限流降级配置（Redis 异常时兜底）
    rate-limit-fallback:
      enabled: true          # 是否启用降级
      fallback-qps: 100      # 降级后的 QPS
      log-fallback: true     # 是否记录降级日志
    
    # 集群配置
    cluster:
      enabled: false                    # 集群模式总开关
      circuit-breaker-redis: false      # 熔断器使用 Redis 存储
      ip-list-redis: false              # IP 名单使用 Redis 存储
      ip-list-local-cache-seconds: 60   # IP 名单本地缓存时间
```

### 配置参数说明

| 参数 | 类型 | 默认值 | 说明 |
|------|------|--------|------|
| `enabled` | boolean | true | 组件总开关 |
| `global-qps` | double | 1000 | 全局 QPS 限制 |
| `redis-key-prefix` | String | "guard:" | Redis Key 前缀 |
| `blacklist` | List | [] | 全局黑名单 IP 列表 |
| `whitelist` | List | [] | 全局白名单 IP 列表 |
| `circuit-breaker.enabled` | boolean | true | 熔断开关 |
| `circuit-breaker.failure-rate-threshold` | int | 50 | 失败率阈值(%) |
| `circuit-breaker.wait-duration-in-open-state` | long | 60000 | 熔断持续时间(ms) |
| `rate-limit-fallback.enabled` | boolean | true | 降级开关 |
| `rate-limit-fallback.fallback-qps` | double | 100 | 降级后 QPS |
| `cluster.enabled` | boolean | false | 集群模式开关 |

---

## 高级特性

### 1. 限流自动降级

当 Redis 不可用时，自动降级为本地内存限流：

```yaml
interface:
  guard:
    rate-limit-fallback:
      enabled: true
      fallback-qps: 100
      log-fallback: true
```

**降级行为：**
- Redis 异常时自动切换 Guava RateLimiter
- Redis 恢复后自动切回分布式限流
- 支持指数退避检查（5s → 10s → 20s → ... → 5min）

### 2. 切面执行顺序

切面按以下顺序执行（通过 `@Order` 控制）：

```
请求 → IP白名单(@Order 1) → IP黑名单(@Order 2) → 限流(@Order 3) → 熔断(@Order 4) → 业务方法
```

### 3. 异常响应格式

| 异常类型 | HTTP 状态码 | 响应示例 |
|----------|-------------|----------|
| 限流触发 | 429 | `{"code": 429, "message": "系统繁忙"}` |
| 熔断触发 | 503 | `{"code": 503, "message": "服务不可用"}` |
| 黑名单 | 403 | `{"code": 403, "message": "IP被限制"}` |
| 白名单 | 403 | `{"code": 403, "message": "IP不在白名单"}` |

---

## 集群部署

### 单机模式（默认）

- 限流：Redis 分布式限流
- 熔断：内存滑动窗口（每个实例独立）
- IP名单：内存 HashSet

### 集群模式

```yaml
interface:
  guard:
    cluster:
      enabled: true
      circuit-breaker-redis: true      # 熔断状态共享
      ip-list-redis: true              # IP 名单共享
      ip-list-local-cache-seconds: 60  # 本地缓存 60 秒
```

**集群模式特点：**
- 熔断状态跨实例共享
- IP 名单统一配置，自动同步
- 本地缓存减少 Redis 访问压力

---

## 最佳实践

### 1. 限流策略选择

| 场景 | 推荐方式 | QPS 建议 |
|------|----------|----------|
| 公开 API | 全局限流 | 1000+ |
| 下载接口 | IP 限流 | 5-10 |
| 用户操作 | 用户限流 | 20-50 |
| 核心接口 | 接口限流 | 100-200 |

### 2. 熔断配置建议

| 服务类型 | 失败率阈值 | 熔断时间 | 窗口大小 |
|----------|------------|----------|----------|
| 核心服务 | 30% | 30s | 50 |
| 普通服务 | 50% | 60s | 100 |
| 非关键服务 | 70% | 30s | 20 |

### 3. 组合使用示例

```java
@RestController
@RequestMapping("/api/order")
public class OrderController {

    /**
     * 创建订单：多重防护
     */
    @IpBlacklist({"192.168.1.100"})                    // 1. 拦截恶意 IP
    @RateLimit(limitType = LimitType.USER, qps = 5)    // 2. 每用户每秒 5 次
    @CircuitBreaker(                                   // 3. 熔断保护
        name = "create-order",
        failureRateThreshold = 50,
        fallbackMethod = "createOrderFallback"
    )
    @PostMapping
    public Result createOrder(@RequestBody OrderDTO dto) {
        return orderService.create(dto);
    }
    
    public Result createOrderFallback(OrderDTO dto) {
        return Result.fail("系统繁忙，请稍后再试");
    }
}
```

---

## 更新日志

### v1.0.0
- 限流：支持 DEFAULT/IP/USER/API/CUSTOM 多种维度
- 熔断：支持降级、半开状态、业务异常识别
- IP黑白名单：支持注解和全局配置
- 自动降级：Redis 异常时自动切换本地限流
- 集群支持：可选 Redis 存储共享状态
