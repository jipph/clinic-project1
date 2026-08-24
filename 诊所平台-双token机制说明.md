# 诊所管理系统 — 双 Token 认证机制说明

> 本文档说明项目从「单 Token」升级到「双 Token + HttpOnly Cookie」的认证方案。

---

## 1. 概述

双 Token 认证是业界标准方案：**短命的 Access Token 用于访问接口，长命的 Refresh Token 用于刷新 Access**，配合 HttpOnly Cookie 提升安全性。

| 痛点（单 token 的不足） | 双 token 的解法 |
|:---|:---|
| 单个 token 泄露，攻击者能用 2 小时 | Access 短命（30min），泄露影响小 |
| 长期 token 不安全 | Refresh 长命但藏在 HttpOnly Cookie，JS 偷不到 |

---

## 2. Token 分工

| Token | 有效期 | 存哪 | 用途 |
|:---|:---|:---|:---|
| Access Token | 30 分钟 | 前端 localStorage | 访问业务接口，放 Header |
| Refresh Token | 7 天 | HttpOnly Cookie | Access 过期后，换新的 Access |

**核心思想**：短命 Access + 长命 Refresh 分离，泄露风险最小化。

---

## 3. 涉及文件

### 后端

| 文件 | 改动 |
|:---|:---|
| `JwtUtil.java` | generate 加参数 + generateAccessToken/generateRefreshToken |
| `application.yml` | 加 access-expiration、refresh-expiration |
| `AuthService.java` | login 签两个 token、refresh 方法、logout 删两个 key |
| `AuthController.java` | login 写 Cookie、logout 清 Cookie、refresh 接口 |
| `AuthInterceptor.java` | 删掉续期逻辑 |
| `WebConfig.java` | 排除 refresh 接口 |

### 前端

| 文件 | 改动 |
|:---|:---|
| `Login.vue` | 存 accessToken |
| `request.js` | 401 自动刷新并重试 + withCredentials |
| 9 个页面 | logout 改删 accessToken |

---

## 4. 四个核心流程

### 4.1 登录：签两个 Token + 写 Cookie

```
① 前端 POST /api/auth/login { phone, password }
② AuthService.login 校验密码（BCrypt）+ 登录限流
③ 签发 Access Token（30min）+ Refresh Token（7天）
④ Redis 写入：
     token:access:{userId} = accessToken，TTL 30 分钟
     token:refresh:{userId} = refreshToken，TTL 7 天
⑤ Controller 把 refreshToken 写 HttpOnly Cookie
⑥ body 只返回 accessToken（refreshToken 已从 body 移除）
⑦ 前端存 accessToken 到 localStorage
```

**关键代码**（AuthController.login）：

```java
String refreshToken = (String) data.get("refreshToken");
Cookie cookie = new Cookie("refreshToken", refreshToken);
cookie.setHttpOnly(true);              // JS 读不到
cookie.setPath("/");
cookie.setMaxAge(7 * 24 * 60 * 60);    // 7 天
response.addCookie(cookie);
data.remove("refreshToken");           // 从 body 删掉，只通过 Cookie 传
```

### 4.2 访问接口：Access Token 校验

```
① 前端 request 拦截器读 localStorage 的 accessToken
② 加到 Authorization: Bearer <accessToken>
③ 后端拦截器：
    ├─ OPTIONS 预检 → 放行
    ├─ 无 token → 401
    ├─ 查黑名单 blacklist:{token} → 命中 → 401
    ├─ 校验 JWT 签名 → 失败 → 401
    └─ 校验 @RequireRole → 无权限 → 403
④ 放行
```

**注意**：双 token 机制下，**Access Token 不续期**（删掉了单 token 的续期逻辑）。因为 Access 短命是设计初衷，过期了用 Refresh 换新的。

### 4.3 Access 过期：自动刷新（核心！）

```
① 业务接口返回 401（Access 过期）
② 前端响应拦截器捕获 401
③ 用原生 axios 调 POST /api/auth/refresh
    （浏览器自动带 Cookie 里的 refreshToken）
④ 后端 AuthService.refresh：
    ├─ 校验 refreshToken 签名/过期
    ├─ 查 Redis token:refresh:{userId} 是否匹配（防伪造）
    ├─ 签发新 Access Token（30min）
    └─ 更新 Redis token:access:{userId}
⑤ 前端拿到新 accessToken，存 localStorage
⑥ 用新 token 重试刚才失败的请求
⑦ 用户无感，正常拿到数据
```

**关键代码**（request.js 响应拦截器）：

```js
if (error.response && error.response.status === 401) {
  try {
    const refreshResult = await axios.post('/api/auth/refresh', {}, { withCredentials: true })
    if (refreshResult.data.code === 200) {
      const newToken = refreshResult.data.data.accessToken
      localStorage.setItem('accessToken', newToken)
      error.config.headers.Authorization = 'Bearer ' + newToken
      return request(error.config)   // 重试原请求
    }
  } catch (e) { }
  // refresh 也失败 → 清空 → 跳登录
  localStorage.removeItem('accessToken')
  window.location.href = '/login'
}
```

**两个关键设计**：

1. **用原生 `axios.post` 调 refresh，不走 `request` 实例**——否则 refresh 本身也走响应拦截器，如果 refresh 也 401，会死循环。

2. **`withCredentials: true`**——跨域时浏览器默认不带 Cookie，加这个才能带上 refreshToken。

### 4.4 登出：两个 Token 都失效

```
① 前端 POST /api/auth/logout（带 accessToken）
② AuthService.logout：
    ├─ accessToken 加黑名单（TTL = 剩余时间）
    ├─ 删 Redis token:access:{userId}
    └─ 删 Redis token:refresh:{userId}
③ Controller 清 Cookie（MaxAge=0）
④ 前端清 localStorage（accessToken + role）
```

**关键理解**：refreshToken 不用加黑名单，因为删了 Redis 里的 `token:refresh:{userId}` 后，refresh 接口查不到匹配的 token，自然失效。

---

## 5. Redis Key + Cookie 设计

| Key | 结构 | TTL | 作用 |
|:---|:---|:---|:---|
| `token:access:{userId}` | String | 30min | 记录活跃 Access，登出删除 |
| `token:refresh:{userId}` | String | 7 天 | 记录活跃 Refresh，refresh 时校验匹配 |
| `blacklist:{token}` | String | 剩余时间 | Access 登出黑名单 |

| Cookie | 属性 | 作用 |
|:---|:---|:---|
| `refreshToken` | HttpOnly, Path=/, MaxAge=7天 | 存 Refresh Token，JS 读不到 |

---

## 6. 核心设计思想

### 6.1 为什么 Refresh 放 HttpOnly Cookie

```
localStorage 存 token：
  XSS 注入恶意脚本 → 脚本能读到 token → 被盗

HttpOnly Cookie 存 token：
  JS 读不到 → 就算被 XSS，也偷不走
  浏览器自动带 → 前端代码更省事
```

### 6.2 为什么 Access 不续期

单 token 靠「续期」实现活跃用户不过期。双 token 不需要：

```
Access 过期 → 前端自动用 Refresh 换新 → 用户无感
```

如果给 Access 续期，反而失去「短命 Access」的安全意义（短命就是为了泄露影响小）。

### 6.3 为什么 refresh 接口要排除拦截器

refresh 接口不带 Access Token（用的是 Cookie 的 Refresh Token）。如果不排除，拦截器发现没有 Access Token 就返回 401，refresh 永远调不通。

---

## 7. 单 Token vs 双 Token 对比

| 维度 | 单 Token | 双 Token |
|:---|:---|:---|
| token 数量 | 1 | 2（Access + Refresh） |
| Access 有效期 | 2 小时（靠续期） | 30 分钟（不续期） |
| 过期处理 | Redis 续期 | Refresh 换新 |
| Refresh 存哪 | — | HttpOnly Cookie |
| 登出失效 | 黑名单 | 黑名单 + 删两个 key |
| 安全性 | 一般（单 token 泄露影响 2h） | 高（Access 短命，Refresh 藏 Cookie） |
| 复杂度 | 简单 | 复杂（前端要处理自动刷新） |

---

## 8. 完整生命周期

```
登录 ──→ Access(30min) + Refresh(7天, HttpOnly Cookie)
  │
  ├─ 访问接口 ──→ Access 有效 → 正常
  │              Access 过期 → 401 → 自动 Refresh → 换新 → 重试
  │
  ├─ Refresh 也过期 ──→ 重新登录
  │
  └─ 登出 ──→ Access 黑名单 + 删两个 Redis key + 清 Cookie
```

---

## 9. 遗留说明

- 前端并发请求同时 401 时，目前会触发多次 refresh（简单版未做「并发去重」）。生产环境可用「单例刷新 + 请求队列」优化。
- Cookie 未设 `Secure`（生产 HTTPS 环境应加上 `cookie.setSecure(true)`）。
