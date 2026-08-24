# 双 Token 认证 — 进阶面试题（5 题）

> 这 5 题考察对双 Token 机制细节的深入理解，比基础题更能体现真实水平。

---

## 问题 1：登录限流 Redis Key 过期时长？和 refreshToken 有效期关联吗？

**答：10 分钟，和 refreshToken 完全独立，没有关联。**

```java
// 登录限流：TTL 10 分钟
redisTemplate.expire(limitKey, 10, TimeUnit.MINUTES);

// refreshToken：7 天
redisTemplate.opsForValue().set("token:refresh:" + id, refreshToken, 7, TimeUnit.DAYS);
```

| 配置 | 时长 | 用途 |
|:---|:---|:---|
| 登录限流 `login:limit:{phone}` | 10 分钟 | 短窗口防暴力破解 |
| refreshToken | 7 天 | 会话有效期 |

两者目的不同：限流是**短窗口计数**，refreshToken 是**长效会话**，各自独立。

---

## 问题 2：是否实现 refreshToken 滚动更新机制？

**答：没有。当前 refresh 接口只换新 accessToken，refreshToken 保持不变。**

```java
public Map<String,Object> refresh(String refreshToken) {
    // 只生成新 accessToken
    String newAccess = jwtUtil.generateAccessToken(...);
    // refreshToken 不变，继续用原来的
    return { accessToken: newAccess };
}
```

**滚动更新（refresh token rotation）**：每次 refresh 时，**同时换新 refreshToken**，旧的作废。好处：refreshToken 泄露被攻击者用了，正常用户下次 refresh 发现旧 token 失效，能察觉泄露。

**加分话术**：

> "当前只换 accessToken 没做滚动更新，是简化了。生产环境应该做 refresh token rotation，每次刷新同时轮换 refreshToken，这样能检测到 token 泄露。"

**会答这个反而加分**——说明知道这个安全机制，只是项目里没实现。

---

## 问题 3：role 是写入 JWT 内部，还是存 Redis 供拦截器读？

**答：写入 JWT 内部（claim 里），拦截器从 JWT 解析，不存 Redis。**

```java
// 生成 JWT 时，role 写入 claim
Jwts.builder()
    .subject(userId.toString())
    .claim("role", role)   // ← role 写进 JWT
    ...

// 拦截器读 role：从 JWT 解析
String role = jwtUtil.getRole(token);  // 解析 claim，不是查 Redis
```

**设计原因**：JWT 的核心是「**令牌自包含**」——用户信息（userId、role）都藏在 token 里，服务端不用查库/查 Redis 就知道是谁，体现 JWT 无状态特性。

Redis 只存 token 本身（做黑名单、登出），不存 role 这类业务信息。

---

## 问题 4：黑名单存 accessToken 还是 refreshToken？过期时间怎么设？

**答：黑名单只存 accessToken，refreshToken 通过删 Redis key 失效。**

```java
public void logout(String token) {  // token 是 accessToken
    long remaining = jwtUtil.getRemainingMillis(token);
    // 只把 accessToken 加黑名单，TTL = 剩余时间
    redisTemplate.opsForValue().set("blacklist:" + token, "1", remaining, MILLISECONDS);
    // refreshToken 通过"删 Redis key"失效
    redisTemplate.delete("token:refresh:" + userId);
}
```

| token | 失效方式 | 为什么 |
|:---|:---|:---|
| accessToken | 加黑名单（TTL=剩余时间） | 拦截器查黑名单拦它 |
| refreshToken | 删 Redis 的 `token:refresh:{id}` | refresh 接口查 Redis 匹配，删了就不匹配 |

**黑名单 TTL 设计**：设 `remaining`（token 剩余时间），不是永久。因为 accessToken 30 分钟自然过期，黑名单没必要活更久——token 过期了黑名单也过期，**不浪费内存**。

---

## 问题 5：跨域场景下，前端需要配置 withCredentials 才能自动带 Cookie 吗？

**答：需要。跨域请求默认不带 Cookie，必须前端 + 后端都配。**

```js
// 前端：axios 配置 withCredentials
const request = axios.create({
    baseURL: '/api',
    withCredentials: true   // ← 让浏览器跨域带 Cookie
})
```

```java
// 后端：CORS 配置 allowCredentials
registry.addMapping("/**")
        .allowCredentials(true);   // ← 允许携带凭证
```

**原理**：浏览器**默认跨域请求不带 Cookie**（安全策略，防 CSRF）。要带 Cookie 需要**三处配合**：
1. 前端 `withCredentials: true`
2. 后端 `allowCredentials(true)`
3. 后端 `allowedOriginPatterns("*")`（不能用 `allowedOrigins("*")`，它和 credentials 冲突）

**补充**：项目用了 Vite 代理（前端 5173 → 后端 8080），浏览器视角是"同源"，Cookie 会自动带。配 withCredentials 是**双保险**，也为了真正跨域时能工作。

---

## 总结：5 题考察的能力

| 问题 | 考察点 |
|:---|:---|
| 1 限流时长 | 各配置的独立性 |
| 2 滚动更新 | 是否了解 refresh token rotation 安全机制 |
| 3 role 存哪 | 理解 JWT「自包含」特性 |
| 4 黑名单 | 两个 token 失效方式的设计 |
| 5 withCredentials | 跨域 Cookie 的三处配合 |

**最容易加分的是问题 2（滚动更新）**——主动承认"没做，但知道应该做"，比假装做了更显真实。
