# 诊所管理系统 — Day 5 开发总结

> 日期：2026-08-14 | 主题：联调测试 + 权限落地 + 跨域配置 + 交付

---

## 1. 完成的任务

| 任务 ID | 任务 | 模块 | 涉及技术 |
|:---|:---|:---|:---|
| T-01 | 端到端联调测试 | 全系统 | Postman 全流程 |
| A-02 收尾 | 角色权限落地 | 各 Controller | @RequireRole 注解应用 |
| — | 跨域配置 | clinic-common | CORS |
| — | 拦截器 OPTIONS 放行 | clinic-common | HandlerInterceptor |

### 1.1 端到端联调测试（T-01）

完整诊疗闭环走通：

```
药房建药品 → 入库 → 医生建患者 → 接诊 → 病历 → 开处方 → 药房查待发药 → 收费 → 发药 → 库存扣减
```

**验证结果**：
- 处方创建后 `prescription:pending` 队列有记录
- 发药后队列移除、库存按 FIFO 扣减（阿莫西林 100→91，布洛芬 50→46）
- 收费记录写入 Redis `pay:{id}`

### 1.2 角色权限落地（A-02 收尾）

8 个 Controller 加 `@RequireRole` 注解：

| Controller | 角色 | 说明 |
|:---|:---|:---|
| Patient / AdmissionLog / Dossier | DOCTOR, ADMIN | 医生端 |
| Prescription | DOCTOR, ADMIN | 医生端，`/pending` 例外 |
| Drug / Stock / Pay / Dispense | PHARMACIST, ADMIN | 药房端 |
| Auth | 公开 | 登录/注册 |

`/pending` 特殊处理：药房也要查待发药队列，方法级注解覆盖类注解。

### 1.3 跨域配置（新增）

`WebConfig` 加 `addCorsMappings`，解决前端 Vue(5173) 访问后端(8080) 的跨域问题。

---

## 2. 遇到的问题及解决方案

### 问题 1：拦截器只读方法注解，类注解不生效

**现象**：`@RequireRole` 加在 Controller 类上，权限校验不生效。

**原因**：`method.getMethodAnnotation()` 只找方法上的注解，不读类注解。

**解决**：先读方法注解，没有就读类注解：
```java
RequireRole requireRole = method.getMethodAnnotation(RequireRole.class);
if (requireRole == null) {
    requireRole = method.getBeanType().getAnnotation(RequireRole.class);
}
```

### 问题 2：pending 接口角色冲突

**现象**：`PrescriptionController` 类上标了 `DOCTOR, ADMIN`，但 `/pending` 是药房查待发药的接口，药房访问被 403。

**原因**：类级注解粒度太粗，无法区分「开处方」（医生）和「查待发药」（药房）。

**解决**：`/pending` 方法单独加 `@RequireRole({"PHARMACIST", "ADMIN"})`，方法注解优先于类注解。

### 问题 3：跨域问题

**现象**：前端 Vue 跑 5173 端口，后端 8080 端口，浏览器同源策略拦截请求。

**原因**：协议、域名、端口任一不同就算跨域。

**解决**：后端加 CORS 配置，允许跨域请求。

### 问题 4：OPTIONS 预检请求被拦截

**现象**：跨域请求前浏览器会发 OPTIONS 预检，被拦截器拦下返回 401。

**解决**：拦截器开头加 `if ("OPTIONS".equals(request.getMethod())) return true;` 直接放行。

### 问题 5：越权功能「空转」

**现象**：写了 `@RequireRole` 注解和拦截器，但没加到任何 Controller 上，权限校验形同虚设。

**解决**：逐个 Controller 加注解，并区分医生端/药房端角色。

---

## 3. 新增知识点

### 3.1 CORS 跨域机制

| 概念 | 说明 |
|:---|:---|
| 同源策略 | 协议 + 域名 + 端口全相同才算同源 |
| 预检请求 OPTIONS | 跨域复杂请求前，浏览器先发 OPTIONS 探路 |
| `allowCredentials(true)` | 允许携带 Authorization/Cookie |
| `allowedOriginPatterns("*")` | 配合 credentials 时不能用 `allowedOrigins("*")` |

### 3.2 自定义注解的类/方法双级应用

```java
@Target({ElementType.METHOD, ElementType.TYPE})  // 支持方法和类
public @interface RequireRole {
    String[] value();
}
```

拦截器读取优先级：**方法注解 > 类注解**。

### 3.3 角色权限设计（简化 RBAC）

- 三种角色：DOCTOR（医生）、PHARMACIST（药房）、ADMIN（管理员）
- ADMIN 加入所有角色的白名单，实现「管理员可访问所有」
- 注解声明式权限：`@RequireRole({"DOCTOR", "ADMIN"})`

---

## 4. 完整技术栈落地总结

| 层级 | 技术 | 使用情况 |
|:---|:---|:---|
| 后端框架 | Spring Boot 3 | ✅ Controller/Service/拦截器 |
| ORM | MyBatis-Plus | ✅ BaseMapper/LambdaQueryWrapper/@TableLogic/分页/自动填充 |
| 数据库 | MySQL 8.0 | ✅ 9 张表 |
| 缓存/队列/限流 | Redis 7 | ✅ 8 种 Key（String/Hash/List/ZSet） |
| 认证 | JWT + BCrypt | ✅ Token + 黑名单 + 续期 |
| 权限 | 自定义注解 + 拦截器 | ✅ @RequireRole |
| 跨域 | CORS | ✅ WebConfig |
| 事务 | @Transactional | ✅ 发药扣库存 |

---

## 5. 一周计划完成情况

| 日期 | 主题 | 状态 |
|:---|:---|:---|
| Day 1 | 基础设施 + 认证 | ✅ |
| Day 2 | 核心业务层 | ✅ |
| Day 3 | 诊疗闭环 | ✅ |
| Day 4 | 药房 + 权限 | ✅ |
| Day 5 | 联调 + 交付 | ✅ 后端全部完成 |

**后端 5 天计划全部完成！** 9 张表、8 种 Redis 数据结构、完整诊疗闭环、角色权限、跨域配置。

---

## 6. 后续可做（进阶方向）

| 方向 | 内容 |
|:---|:---|
| 前端 | Vue 3 + Element Plus，8 个业务页面 + 登录页 |
| 高并发 | 滑动窗口限流、缓存击穿锁、布隆过滤器 |
| Docker | 一键启动 MySQL + Redis |
| 参考项目 | 借鉴 Ma-Liang-Clinic 的功能 |
