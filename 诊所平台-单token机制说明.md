# 诊所管理系统 — 单 Token 认证机制说明

> 本文档说明项目的认证机制：JWT 单 Token + Redis 黑名单/续期兜底。

---

## 1. 概述

本项目采用 **单 Token 认证**：登录签发一个 JWT，配合 Redis 解决 JWT 的两个原生痛点。

| 痛点 | 说明 |
|:---|:---|
| JWT 过期后要重新登录 | 每次请求续期 Redis TTL，活跃用户永不过期 |
| JWT 登出后仍然有效 | Redis 黑名单，登出立即失效 |

**核心思想**：JWT 本身是无状态的（服务端不存），但通过 Redis 给它"加状态"，实现可控的会话管理。

---

## 2. 涉及的文件

| 文件 | 作用 |
|:---|:---|
| `clinic-common/.../util/JwtUtil.java` | JWT 生成、校验、解析 |
| `clinic-auth/.../service/AuthService.java` | 登录（签发+存Redis）、登出（黑名单） |
| `clinic-common/.../config/AuthInterceptor.java` | 请求拦截（校验+黑名单+续期） |
| `clinic-auth/.../controller/AuthController.java` | 注册/登录/登出接口 |
| `clinic-common/.../config/RedisConfig.java` | Redis 序列化配置 |

---

## 3. 三个核心流程

### 3.1 登录：签发 Token 并存入 Redis

```
① 前端 POST /api/auth/login { phone, password }
② AuthService.login 校验密码（BCrypt）
③ JwtUtil.generate(userId, role) 签发 JWT（有效期 2 小时）
④ Redis 写入 token:{userId} = token，TTL = 2 小时
⑤ 返回 { token, userId, role, name } 给前端
⑥ 前端存 localStorage
```

**关键代码**（AuthService.java）：

```java
String token = jwtUtil.generate(user.getId(), user.getRole());
// 写入 Redis：key = token:{userId}，value = token，TTL 2 小时
redisTemplate.opsForValue().set("token:" + user.getId(), token, 2, TimeUnit.HOURS);
```

**JWT 结构**（JwtUtil.generate）：

```java
Jwts.builder()
    .subject(userId.toString())    // 存 userId
    .claim("role", role)           // 存角色
    .issuedAt(now)                 // 签发时间
    .expiration(now + 2h)          // 过期时间
    .signWith(key)                 // HMAC 签名
    .compact();
```

### 3.2 请求：拦截器校验 + 续期

```
① 前端请求带 Authorization: Bearer <token>
② 拦截器 preHandle：
    ├─ OPTIONS 预检请求 → 直接放行
    ├─ 无 token → 401
    ├─ 查黑名单 blacklist:{token} → 存在 → 401（已登出）
    ├─ JWT 签名/有效期校验 → 失败 → 401
    ├─ 刷新 Redis TTL：token:{userId} 续期 2 小时
    └─ 校验 @RequireRole 角色 → 无权限 → 403
③ 放行，进入 Controller
```

**关键代码**（AuthInterceptor.java）：

```java
// ① 查黑名单
Object blacklisted = redisTemplate.opsForValue().get("blacklist:" + token);
if (blacklisted != null) { 401 }

// ② 校验 JWT
if (!jwtUtil.validate(token)) { 401 }

// ③ 续期：刷新 Redis TTL
String userId = jwtUtil.getUserId(token);
redisTemplate.expire("token:" + userId, 2, TimeUnit.HOURS);

// ④ 角色校验（方法注解 > 类注解）
RequireRole requireRole = method.getMethodAnnotation(RequireRole.class);
if (requireRole == null) {
    requireRole = method.getBeanType().getAnnotation(RequireRole.class);
}
if (requireRole != null && !Arrays.asList(requireRole.value()).contains(role)) {
    403
}
```

### 3.3 登出：加入黑名单 + 删除活跃 Token

```
① 前端 POST /api/auth/logout（带 token）
② 计算 token 剩余有效时间
③ Redis 写入 blacklist:{token} = "1"，TTL = 剩余时间
④ Redis 删除 token:{userId}
⑤ 之后用这个 token 访问 → 拦截器查黑名单命中 → 401
```

**关键代码**（AuthService.logout）：

```java
public void logout(String token) {
    long remaining = jwtUtil.getRemainingMillis(token);
    if (remaining > 0) {
        // 加入黑名单，TTL = token 剩余有效时间（自动过期）
        redisTemplate.opsForValue().set("blacklist:" + token, "1", remaining, TimeUnit.MILLISECONDS);
    }
    String userId = jwtUtil.getUserId(token);
    redisTemplate.delete("token:" + userId);   // 删除活跃 token
}
```

---

## 4. Redis Key 设计

| Key | 结构 | TTL | 作用 |
|:---|:---|:---|:---|
| `token:{userId}` | String | 2h | 记录活跃 token，用于续期和登出删除 |
| `blacklist:{token}` | String | token 剩余时间 | 登出黑名单，拦截已登出的 token |
| `login:limit:{phone}` | String(计数器) | 10min | 登录限流（辅助） |

---

## 5. 核心设计思想

### 5.1 为什么 JWT 需要 Redis 兜底

JWT 是**无状态**的，服务端不存任何信息，靠签名自证。这带来两个问题：

| 问题 | 原因 | Redis 解法 |
|:---|:---|:---|
| 登出后 token 仍有效 | 服务端没法"作废"一个 JWT | 黑名单 `blacklist:{token}` |
| 过期要重新登录 | JWT 有过期时间，无法续 | 续期 `token:{userId}` 刷新 TTL |

### 5.2 续期的逻辑

JWT 本身的过期时间（2h）是**写死的**，改不了。但 Redis 的 TTL 可以刷新。

拦截器每次请求都执行 `expire("token:"+userId, 2h)`，只要用户持续活跃，Redis 里的 key 就永不过期。虽然 JWT 本身 2h 会过期，但续期只是保持 Redis 里的会话记录，实际拦截器校验的是 JWT 签名（2h 内有效）+ 黑名单。

### 5.3 黑名单的巧妙之处

黑名单的 TTL 设为 **token 的剩余有效时间**，而不是永久：

```java
long remaining = jwtUtil.getRemainingMillis(token);  // 剩余多久
set("blacklist:" + token, "1", remaining);            // 黑名单只活这么久
```

这样做的原因：token 本身 2h 后自然过期，黑名单没必要永久存在。等 token 自然过期了，黑名单也跟着过期，**不浪费内存**。

---

## 6. 单 Token 的完整生命周期

```
登录 ──→ JWT(2h) + Redis token:{userId}(2h)
  │
  ├─ 持续使用 ──→ 每次请求续期 Redis TTL（活跃用户永不过期）
  │
  ├─ 登出 ──→ blacklist:{token}(剩余时间) + 删 token:{userId}
  │              ↓
  │          旧 token 访问 → 黑名单命中 → 401
  │
  └─ 不活跃 ──→ 2h 后 JWT 过期 + Redis TTL 到期 → 需要重新登录
```

---

## 7. 与双 Token 的对比

| 维度 | 单 Token（本项目） | 双 Token |
|:---|:---|:---|
| token 数量 | 1 | 2（Access + Refresh） |
| 过期处理 | Redis 续期 | Refresh 换新 Access |
| 登出失效 | Redis 黑名单 | 需额外处理 |
| 复杂度 | 简单 | 复杂 |
| 依赖 Redis | 强 | 可弱 |

本项目选择单 Token，是因为单体小系统 + 学习场景下，简单够用。双 Token 更适合安全要求高、需要长期免登录的大型系统。
