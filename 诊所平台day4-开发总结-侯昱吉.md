# 诊所管理系统 — Day 4 开发总结

> 日期：2026-08-14 | 主题：药房闭环 + 权限 + Redis 限流

---

## 1. 完成的任务

| 任务 ID | 任务 | 模块 | 涉及技术 |
|:---|:---|:---|:---|
| P-04 | 收费管理 | clinic-pharmacy | MyBatis-Plus、Redis String 缓存 |
| A-02 | 角色权限拦截器 | clinic-common | HandlerInterceptor、自定义注解 |
| R-04 | 登录限流 | clinic-auth | Redis 计数器、TTL |
| P-01 | 发药确认 | clinic-pharmacy | 事务、FIFO 扣库存、Redis List/ZSet |

### 1.1 收费管理（P-04）

| 文件 | 路径 |
|:---|:---|
| PayRecord 实体 | `clinic-pharmacy/.../entity/PayRecord.java` |
| PayRecordMapper | `clinic-pharmacy/.../mapper/PayRecordMapper.java` |
| PayRecordService | `clinic-pharmacy/.../service/PayRecordService.java` |
| PayRecordController | `clinic-pharmacy/.../controller/PayRecordController.java` |
| PayMethodEnum | `clinic-common/.../constant/PayMethodEnum.java` |
| PayStatusEnum | `clinic-common/.../constant/PayStatusEnum.java` |

**Redis 缓存**：收费记录写入 `pay:{recordId}`（TTL 1h），退费时清除缓存。

### 1.2 角色权限拦截器（A-02）

| 文件 | 路径 |
|:---|:---|
| RequireRole 注解 | `clinic-common/.../annotation/RequireRole.java` |
| AuthInterceptor | `clinic-common/.../config/AuthInterceptor.java` |
| WebConfig | `clinic-common/.../config/WebConfig.java` |

**拦截器校验流程**：

```
请求 → 取 Authorization Header
  ├─ 无 Token → 401
  ├─ 查黑名单 blacklist:{token} → 存在 → 401
  ├─ JWT 校验失败 → 401
  ├─ 刷新 Token TTL（续期 2h）
  ├─ 方法有 @RequireRole → 角色不匹配 → 403
  └─ 放行
```

WebConfig 注册拦截器，排除 `/api/auth/login`、`/api/auth/register`。

### 1.3 登录限流（R-04）

改 `AuthService.login`：`login:limit:{phone}` 计数器，5 次/10 分钟，登录成功清除计数。

### 1.4 发药确认（P-01）

| 文件 | 路径 |
|:---|:---|
| DispenseService | `clinic-pharmacy/.../service/DispenseService.java` |
| DispenseController | `clinic-pharmacy/.../controller/DispenseController.java` |
| FrequencyEnum | `clinic-common/.../constant/FrequencyEnum.java` |

**发药流程**（含事务）：

```
confirmDispense
  ├─ ① 扣库存（FIFO，最早过期批次先扣）—— 失败则事务回滚
  ├─ ② 处方状态 → DISPENSED
  └─ ③ 移出待发药队列（LREM）
```

---

## 2. 数据库变更

`init.sql` 新增表：

```sql
CREATE TABLE `pay_record` (
    `id`              BIGINT AUTO_INCREMENT PRIMARY KEY,
    `prescription_id` BIGINT NOT NULL COMMENT '处方ID',
    `amount`          DECIMAL(10,2) NOT NULL COMMENT '金额',
    `pay_method`      VARCHAR(20) NOT NULL COMMENT 'CASH/WECHAT/ALIPAY',
    `status`          VARCHAR(20) DEFAULT 'PAID' COMMENT 'PAID/REFUNDED',
    `created_at`      DATETIME DEFAULT CURRENT_TIMESTAMP,
    `updated_at`      DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) COMMENT '收费记录';
```

至此 9 张表全部建齐：user、patient、admission_log、dossier、drug、stock_batch、prescription、prescription_drug、pay_record。

---

## 3. 遇到的问题及解决方案

### 问题 1：`@Retention not applicable to type`

**现象**：定义 `@RequireRole` 注解时报错。

**原因**：把注解写成了普通类 `public class RequireRole`，`@Retention` 只能用在注解定义上。

**解决**：用 `@interface` 定义注解：
```java
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireRole {
    String[] value();
}
```

### 问题 2：黑名单 key 少了冒号

**现象**：拦截器查黑名单 `"blacklist"+token`，永远匹配不上，登出后旧 Token 仍能访问。

**原因**：`AuthService.logout()` 存的是 `"blacklist:" + token`，拦截器少写冒号。

**解决**：统一为 `"blacklist:" + token`。

### 问题 3：导错 Arrays 类

**现象**：`import io.jsonwebtoken.lang.Arrays` 是 JJWT 内部工具类。

**解决**：改用 JDK 自带的 `java.util.Arrays`。

### 问题 4：扣库存没写回数据库

**现象**：发药后库存数量不变。

**原因**：只改了内存里的 `batch.setQuantity()`，没调用 `updateById` 落库。

**解决**：`batch.setQuantity(...)` 后必须 `stockBatchMapper.updateById(batch)`。

### 问题 5：发药顺序错 + 缺事务

**现象**：扣库存中途失败，处方状态已改、队列已移除，数据不一致。

**原因**：
1. 没加 `@Transactional`，每个 UPDATE 独立提交
2. 顺序是「改状态 → 移队列 → 扣库存」，扣库存失败无法回滚前面的操作

**解决**：
1. 加 `@Transactional`
2. 调整顺序：先扣库存（容易失败）→ 改状态 → 移队列
3. Redis 操作不在事务内，靠「数据库全部成功后才动 Redis」保证一致性

### 问题 6：`@PathVariable` vs `@RequestParam` 混用

**现象**：`@PostMapping("{prescriptionId}")` 却用 `@RequestParam` 接参。

**解决**：路径占位符 `{xxx}` 配 `@PathVariable`，查询参数 `?xxx=` 配 `@RequestParam`。

### 问题 7：剂量（小数）与库存（整数）单位不一致

**现象**：`dosage` 是 0.5g（小数），`quantity` 是盒（整数），不能直接相减。

**解决**：发药数量 = `频次次数 × 天数`（整数），剂量 `dosage` 不参与库存计算，只作展示。

---

## 4. 新增知识点

### 4.1 自定义注解 + 拦截器做权限

```java
// 定义注解
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireRole {
    String[] value();
}

// 拦截器读取
RequireRole role = method.getMethodAnnotation(RequireRole.class);
if (role != null && !Arrays.asList(role.value()).contains(userRole)) {
    // 403
}
```

### 4.2 Redis 计数器实现限流

| 方法 | 说明 |
|:---|:---|
| `increment(key)` | 原子自增，key 不存在自动创建为 1 |
| `expire(key, ttl)` | 设过期，保证"窗口期内计数" |
| `delete(key)` | 登录成功清计数 |

### 4.3 事务 @Transactional

- 只回滚**数据库**操作，Redis 不受 Spring 事务管理
- Redis 一致性靠「顺序」保证：数据库成功后才动 Redis
- 容易失败的操作（扣库存）放前面

### 4.4 Redis List 的 LREM

| 参数 | 含义 |
|:---|:---|
| `remove(key, 0, value)` | 删除所有等于 value 的元素 |
| `count > 0` | 从头部删 count 个 |
| `count < 0` | 从尾部删 count 个 |

---

## 5. 当前 Redis Key 全景（完整）

| Key | 结构 | TTL | 说明 |
|:---|:---|:---|:---|
| `token:{userId}` | String | 2h | JWT Token 会话 |
| `blacklist:{token}` | String | Token 剩余有效期 | 登出黑名单 |
| `patient:search:{keyword}:{page}` | String (JSON List) | 5min | 患者搜索缓存 |
| `drug:cache` | Hash (field=drugId) | 30min | 药品全量缓存 |
| `prescription:pending` | List | 无（业务清理） | 待发药处方队列 |
| `stock:expiring` | ZSet (score=时间戳) | 无（业务清理） | 库存过期预警 |
| `pay:{recordId}` | String (JSON) | 1h | 收费记录缓存 |
| `login:limit:{phone}` | String (计数器) | 10min | 登录限流 |

8 种 Redis 数据结构全部到位。

---

## 6. Day 4 vs 原计划对照

| 原计划任务 | 状态 | 备注 |
|:---|:---|:---|
| P-04 收费管理 | ✅ | 含 Redis 缓存 |
| A-02 角色权限拦截器 | ✅ | 含黑名单校验 + TTL 续期 |
| R-04 登录限流 | ✅ | 5 次/10 分钟 |
| P-01 发药确认 | ✅ | 含 FIFO 扣库存 + 事务 |

**后端全部完成！** Day 5 进入联调测试 + Redis 巡检 + 文档交付。
