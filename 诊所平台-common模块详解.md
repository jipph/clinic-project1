# clinic-common 模块详解

> common 模块的定位：**所有模块共享的公共基础设施**。不涉及具体业务，只提供被 auth、core、pharmacy、web 复用的组件。

---

## 1. 模块职责

common 模块用 `api` 方式声明依赖（`java-library` 插件），下游模块引用 `implementation project(':clinic-common')` 就能传递拿到 Spring Boot Web、MyBatis-Plus、Redis、RabbitMQ、JWT 等依赖。

**核心价值**：一套公共代码，四个模块复用，改一处全项目生效。

---

## 2. 组件清单（按功能分类）

### 2.1 统一响应：`Result`

```java
public class Result<T> {
    private int code;       // 状态码（200 成功，500 失败）
    private String message; // 提示信息
    private T data;         // 数据

    public static <T> Result<T> ok(T data) { ... }        // 成功
    public static <T> Result<T> fail(int code, String message) { ... }  // 失败
}
```

**作用**：所有接口返回统一格式 `{ code, message, data }`，前端好处理。

**设计要点**：泛型 `<T>` 支持返回任意类型数据。

### 2.2 异常处理：`BizException` + `GlobalExceptionHandler`

**BizException**（业务异常）：
```java
public class BizException extends RuntimeException {
    public BizException(String message) { super(message); }
}
```

**GlobalExceptionHandler**（全局异常处理器）：
```java
@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(BizException.class)
    public Result<?> handleBizException(BizException e) {
        return Result.fail(500, e.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public Result<?> handleException(Exception e) {
        return Result.fail(500, "系统异常");
    }
}
```

**设计要点**：
- 业务代码抛 `BizException`，全局统一捕获返回错误信息
- Controller 里不用写 try-catch，代码干净
- `@RestControllerAdvice` + `@ExceptionHandler` 是 Spring 的全局异常处理机制

### 2.3 认证工具：`JwtUtil`

```java
@Component
public class JwtUtil {
    // 签发 token（subject 存 userId，claim 存 role）
    public String generate(Long userId, String role, long expireMillis) { ... }

    // 校验签名和有效期
    public boolean validate(String token) { ... }

    // 解析 userId、role
    public String getUserId(String token) { ... }
    public String getRole(String token) { ... }

    // 剩余有效时间（黑名单 TTL 用）
    public long getRemainingMillis(String token) { ... }
}
```

**设计要点**：
- `generate` 带 `expireMillis` 参数 → 支持双 Token（Access 30min / Refresh 7天）
- `getRemainingMillis` 给登出黑名单设 TTL 用（黑名单只活到 token 自然过期）

### 2.4 中间件配置

#### RedisConfig —— 解决双重序列化

```java
@Configuration
public class RedisConfig {
    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory factory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        // key 用 String 序列化（明文）
        template.setKeySerializer(new StringRedisSerializer());
        // value 用 Jackson JSON 序列化（对象直接存）
        Jackson2JsonRedisSerializer<Object> jsonSerializer = new Jackson2JsonRedisSerializer<>(om, Object.class);
        template.setValueSerializer(jsonSerializer);
        // 支持 LocalDateTime
        om.registerModule(new JavaTimeModule());
        // 开启默认类型，反序列化还原成实体类
        om.activateDefaultTyping(...);
    }
}
```

**设计要点**：
- 默认 RedisTemplate 用 JDK 序列化（二进制乱码），自定义成 JSON
- `activateDefaultTyping` 存 `@class` 字段，反序列化时知道还原成什么类型（否则变 LinkedHashMap）
- `JavaTimeModule` 解决 LocalDateTime 序列化报错

#### RabbitMQConfig —— 声明队列

```java
@Configuration
public class RabbitMQConfig {
    public static final String PRESCRIPTION_QUEUE = "prescription.queue";
    public static final String PRESCRIPTION_EXCHANGE = "prescription.exchange";
    public static final String PRESCRIPTION_ROUTING_KEY = "prescription.routing";

    @Bean public Queue prescriptionQueue() { ... }        // 队列
    @Bean public DirectExchange prescriptionExchange() { ... }  // 交换机
    @Bean public Binding prescriptionBinding() { ... }    // 绑定
}
```

**设计要点**：队列名、交换机名、路由键抽成常量，生产者和消费者都引用，避免手写字符串拼错。

#### MyBatisPlusConfig —— ORM 配置

```java
@Configuration
@MapperScan("org.clinic")
public class MyBatisPlusConfig {
    // 分页插件
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
    }

    // 自动填充 createdAt / updatedAt
    @Bean
    public MetaObjectHandler metaObjectHandler() { ... }

    // BCrypt 密码加密器
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
```

**设计要点**：
- `@MapperScan("org.clinic")` 一次扫描所有模块的 Mapper（不用每个 Mapper 都写 @Mapper）
- `MetaObjectHandler` 自动填充时间字段（配合实体 @TableField(fill = ...)）
- PasswordEncoder 放 common，auth 模块注入用

### 2.5 权限控制：`RequireRole` + `AuthInterceptor` + `WebConfig`

#### RequireRole（自定义注解）

```java
@Target({ElementType.METHOD, ElementType.TYPE})  // 方法和类都能用
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireRole {
    String[] value();   // 允许的角色数组
}
```

#### AuthInterceptor（权限拦截器）

```java
@Component
public class AuthInterceptor implements HandlerInterceptor {
    @Override
    public boolean preHandle(request, response, handler) {
        // 1. OPTIONS 预检请求直接放行（跨域）
        // 2. 取 Authorization 头，无则 401
        // 3. 查黑名单 blacklist:{token}，命中则 401（已登出）
        // 4. 校验 JWT 签名，失败则 401
        // 5. 校验 @RequireRole（方法注解优先于类注解），无权限 403
    }
}
```

#### WebConfig（注册拦截器 + 跨域）

```java
@Configuration
public class WebConfig implements WebMvcConfigurer {
    // 跨域配置
    @Override
    public void addCorsMappings(CorsRegistry registry) { ... }

    // 注册拦截器，排除登录/注册/刷新
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns("/api/auth/login", "/api/auth/register", "/api/auth/refresh");
    }
}
```

**设计要点**：
- 拦截器统一做认证 + 权限，Controller 里不用重复写
- 排除登录/注册/刷新接口（这些不需要 access token）

### 2.6 枚举类

| 枚举 | 值 | 作用 |
|:---|:---|:---|
| RoleEnum | DOCTOR / PHARMACIST / ADMIN | 角色 |
| GenderEnum | MALE(1) / FEMALE(0) | 性别 |
| FrequencyEnum | qd/bid/tid/qid/prn | 用药频次（含每天次数） |
| PayMethodEnum | CASH / WECHAT / ALIPAY | 支付方式 |
| PayStatusEnum | PAID / REFUNDED | 支付状态 |

**设计要点**：枚举代替魔法数字/字符串，代码可读性强。如 `GenderEnum.MALE.getCode()` 代替 `1`。

---

## 3. 为什么抽 common 模块（面试点）

| 好处 | 说明 |
|:---|:---|
| **消除重复** | Result、异常、拦截器四个模块都要用，抽出来写一份 |
| **统一规范** | 响应格式、异常处理、权限校验全项目统一 |
| **依赖传递** | `api` 声明，下游模块自动拿到 Spring/Redis/RabbitMQ 依赖 |
| **易维护** | 改一处（如 Redis 序列化），全项目生效 |

---

## 4. common 模块的依赖（api 传递）

```gradle
api 'spring-boot-starter-web'           // @RestController 等
api 'mybatis-plus-spring-boot3-starter' // BaseMapper 等
api 'mysql-connector-j'                 // MySQL 驱动
api 'spring-boot-starter-data-redis'    // RedisTemplate
api 'spring-boot-starter-amqp'          // RabbitTemplate
api 'commons-pool2'                     // Redis 连接池
api 'jjwt-api'                          // JWT
api 'spring-security-crypto'            // BCrypt
```

**关键**：用 `api`（不是 `implementation`），下游模块才能传递拿到这些依赖。这是 Gradle 的依赖传递机制。

---

## 5. 面试高频问题

**Q: 为什么把 Redis 配置放 common 而不是各模块自己配？**
A: Redis 是横切关注点（四个模块都要用），放 common 统一配置，避免重复。而且用 api 传递依赖，下游模块直接注入 RedisTemplate 就能用。

**Q: 全局异常处理怎么做的？**
A: @RestControllerAdvice + @ExceptionHandler，业务抛 BizException，全局统一捕获返回 Result.fail，Controller 不用 try-catch。

**Q: 拦截器怎么实现权限校验的？**
A: 自定义 @RequireRole 注解，拦截器里读方法注解（方法优先于类），比较用户角色和注解要求，不匹配返回 403。
