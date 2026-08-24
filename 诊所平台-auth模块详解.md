# clinic-auth 模块详解

> auth 模块的定位：**用户认证**。负责注册、登录、登出、Token 刷新，是系统所有接口的安全入口。

---

## 1. 组件清单

| 组件 | 作用 |
|:---|:---|
| User 实体 | 用户表映射（手机号、密码、角色） |
| UserMapper | BaseMapper，操作 user 表 |
| AuthService | 注册/登录/登出/刷新的业务逻辑 |
| AuthController | 四个 REST 接口 |

---

## 2. User 实体

```java
@Data
@TableName("user")
public class User {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String phone;      // 手机号（唯一，登录账号）
    private String name;       // 姓名
    private String role;       // 角色 DOCTOR/PHARMACIST/ADMIN
    private String password;   // BCrypt 密文（不存明文）

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
```

**关键**：`password` 存的是 **BCrypt 密文**，不存明文（安全要求）。

---

## 3. 四个核心流程

### 3.1 注册 register

```java
public void register(String phone, String password, String name, String role) {
    // 1. 手机号查重
    User exist = userMapper.selectOne(新 LambdaQueryWrapper 查 phone);
    if (exist != null) throw new BizException("手机已注册");

    // 2. BCrypt 加密密码
    User user = new User();
    user.setPassword(passwordEncoder.encode(password));  // 明文 → 密文

    // 3. 角色默认 DOCTOR
    user.setRole(role != null ? role : "DOCTOR");
    userMapper.insert(user);
}
```

**关键**：`passwordEncoder.encode()` 是 BCrypt 加密，数据库存的是一串不可逆的密文。

### 3.2 登录 login（最复杂）

```java
public Map<String,Object> login(String phone, String password) {
    // ① 登录限流：5 次/10 分钟
    String limitKey = "login:limit:" + phone;
    int count = ...从 Redis 读计数...;
    if (count >= 5) throw new BizException("登录过于频繁");

    // ② 查用户 + 校验密码
    User user = userMapper.selectOne(查 phone);
    if (user == null) { 计数+1; throw "手机号或密码错误"; }
    if (!passwordEncoder.matches(password, user.getPassword())) {
        计数+1; throw "手机号或密码错误";
    }

    // ③ 登录成功，清除限流计数
    redisTemplate.delete(limitKey);

    // ④ 签双 Token
    String accessToken = jwtUtil.generateAccessToken(user.getId(), user.getRole());
    String refreshToken = jwtUtil.generateRefreshToken(user.getId(), user.getRole());

    // ⑤ 存 Redis（TTL 不同）
    redisTemplate.opsForValue().set("token:access:" + id, accessToken, 30, MINUTES);
    redisTemplate.opsForValue().set("token:refresh:" + id, refreshToken, 7, DAYS);

    // ⑥ 返回
    return { accessToken, refreshToken, userId, role, name };
}
```

**三个关键点**：
1. **登录限流**：Redis 计数器，失败 +1，成功清零，防暴力破解
2. **BCrypt 校验**：`matches(明文, 密文)` 验证密码，不是明文比对
3. **双 Token**：签两个不同有效期的 token

### 3.3 登出 logout

```java
public void logout(String token) {
    // 1. Access 加入黑名单（TTL = token 剩余时间）
    long remaining = jwtUtil.getRemainingMillis(token);
    if (remaining > 0) {
        redisTemplate.opsForValue().set("blacklist:" + token, "1", remaining, MILLISECONDS);
    }

    // 2. 删 Redis 两个 key（access 和 refresh 都失效）
    String userId = jwtUtil.getUserId(token);
    redisTemplate.delete("token:access:" + userId);
    redisTemplate.delete("token:refresh:" + userId);
}
```

**关键**：黑名单解决「无状态 JWT 登出后仍有效」的痛点。删 refresh key 让 refresh 接口也失效。

### 3.4 刷新 refresh

```java
public Map<String,Object> refresh(String refreshToken) {
    // 1. 校验 refresh token 签名
    if (!jwtUtil.validate(refreshToken)) throw "登录已过期";

    String userId = jwtUtil.getUserId(refreshToken);
    String role = jwtUtil.getRole(refreshToken);

    // 2. 查 Redis 是否匹配（防伪造/已登出）
    Object stored = redisTemplate.opsForValue().get("token:refresh:" + userId);
    if (stored == null || !stored.toString().equals(refreshToken)) throw "登录已过期";

    // 3. 签新 Access
    String newAccess = jwtUtil.generateAccessToken(Long.valueOf(userId), role);
    redisTemplate.opsForValue().set("token:access:" + userId, newAccess, 30, MINUTES);

    return { accessToken: newAccess, userId, role };
}
```

**关键**：第 2 步查 Redis 匹配，是因为 JWT 本身无法作废，光验签名不够，还要确认「这个 refresh token 还在 Redis 里」（没被登出删掉）。

---

## 4. AuthController 接口

| 接口 | 方法 | 特殊处理 |
|:---|:---|:---|
| `/api/auth/register` | POST | 无 |
| `/api/auth/login` | POST | 写 HttpOnly Cookie 存 refreshToken |
| `/api/auth/logout` | POST | 清 Cookie |
| `/api/auth/refresh` | POST | @CookieValue 读 refreshToken |

### login 写 Cookie

```java
Cookie cookie = new Cookie("refreshToken", refreshToken);
cookie.setHttpOnly(true);        // JS 读不到，防 XSS
cookie.setPath("/");
cookie.setMaxAge(7 * 24 * 60 * 60);  // 7 天
response.addCookie(cookie);
data.remove("refreshToken");     // body 不返回 refresh，只走 Cookie
```

### refresh 读 Cookie

```java
@PostMapping("/refresh")
public Result<?> refresh(@CookieValue(value = "refreshToken", required = false) String refreshToken) {
    if (refreshToken == null) return Result.fail(401, "未登录");
    return Result.ok(authService.refresh(refreshToken));
}
```

---

## 5. 关键设计点总结

| 设计 | 解决的问题 | 技术 |
|:---|:---|:---|
| BCrypt 加密 | 密码不存明文 | passwordEncoder.encode/matches |
| 登录限流 | 防暴力破解 | Redis 计数器 + TTL |
| 双 Token | 过期重登、登出失效 | Access + Refresh 分离 |
| 黑名单 | 无状态 JWT 登出作废 | blacklist:{token} |
| HttpOnly Cookie | 防 XSS 偷 token | cookie.setHttpOnly(true) |
| Redis 匹配校验 | 防伪造 refresh | 比对 Redis 存的 token |

---

## 6. 面试高频问题

**Q: 登录限流怎么实现的？**
A: Redis 计数器，key 是 `login:limit:{phone}`，失败 `increment` 自增，TTL 10 分钟。超过 5 次拒绝登录，成功后 `delete` 清零。

**Q: BCrypt 和 MD5 的区别？**
A: MD5 是哈希（可被彩虹表破解），BCrypt 是加盐的慢哈希，每次加密盐不同，更安全。而且 BCrypt 的 `matches` 是防时序攻击的。

**Q: 登出后 JWT 为什么还能用？怎么解决？**
A: JWT 无状态，服务端不存，无法作废。解决：Redis 黑名单，登出时把 token 加入黑名单（TTL=剩余时间），拦截器查黑名单命中就 401。

**Q: refresh 接口为什么要查 Redis 匹配？**
A: 光验 JWT 签名不够（签名有效但可能已登出），还要确认 refresh token 还在 Redis 里（没被登出删掉），双重校验防伪造。
