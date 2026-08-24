# 诊所管理系统 — Day 2 开发总结

> 日期：2026-08-12 | 主题：核心业务层 + Redis 业务缓存

---

## 1. 完成的任务

| 任务 ID | 任务 | 模块 | 涉及技术 |
|:---|:---|:---|:---|
| C-01 | 患者管理 CRUD + Redis 搜索缓存 | clinic-core | MyBatis-Plus 分页、LambdaQueryWrapper、Redis String |
| C-02 | 接诊挂号 CRUD | clinic-core | MyBatis-Plus、JWT Token 取 doctorId |
| P-02 | 药品目录 CRUD + Redis Hash 缓存 | clinic-pharmacy | MyBatis-Plus、Redis Hash |
| — | RedisConfig 全局修复 | clinic-common | Jackson2JsonRedisSerializer、JavaTimeModule |

### 1.1 患者管理（C-01）

| 文件 | 路径 |
|:---|:---|
| Patient 实体 | `clinic-core/src/main/java/org/clinic/core/entity/Patient.java` |
| PatientMapper | `clinic-core/src/main/java/org/clinic/core/mapper/PatientMapper.java` |
| PatientService | `clinic-core/src/main/java/org/clinic/core/service/PatientService.java` |
| PatientController | `clinic-core/src/main/java/org/clinic/core/controller/PatientController.java` |

**Redis 缓存方案**：Cache-Aside 模式

```
读：请求 → Redis GET patient:search:{keyword}:{page}
         → 命中：直接返回
         → 未命中：查 MySQL → 写入 Redis → 返回

写（增/改/删）：更新 MySQL → 删除所有 patient:search:* 缓存
```

- Key 格式：`patient:search:{keyword}:{page}`
- TTL：5 分钟
- 数据结构：String（JSON）

### 1.2 接诊挂号（C-02）

| 文件 | 路径 |
|:---|:---|
| AdmissionLog 实体 | `clinic-core/src/main/java/org/clinic/core/entity/AdmissionLog.java` |
| AdmissionLogMapper | `clinic-core/src/main/java/org/clinic/core/mapper/AdmissionLogMapper.java` |
| AdmissionLogService | `clinic-core/src/main/java/org/clinic/core/service/AdmissionLogService.java` |
| AdmissionLogController | `clinic-core/src/main/java/org/clinic/core/controller/AdmissionLogController.java` |

**安全要点**：`doctorId` 从 JWT Token 提取，不由前端传入。

```java
String token = authHeader.substring(7);  // 去 "Bearer "
Long doctorId = Long.valueOf(jwtUtil.getUserId(token));
```

### 1.3 药品目录（P-02）

| 文件 | 路径 |
|:---|:---|
| Drug 实体 | `clinic-pharmacy/src/main/java/org/clinic/pharmacy/entity/Drug.java` |
| DrugMapper | `clinic-pharmacy/src/main/java/org/clinic/pharmacy/mapper/DrugMapper.java` |
| DrugService | `clinic-pharmacy/src/main/java/org/clinic/pharmacy/service/DrugService.java` |
| DrugController | `clinic-pharmacy/src/main/java/org/clinic/pharmacy/controller/DrugController.java` |

**Redis 缓存方案**：Hash 结构

```
drug:cache → {
    "1": { Drug JSON },
    "2": { Drug JSON },
    ...
}
```

- Key：`drug:cache`
- TTL：30 分钟
- 药品变更 → 删除整个 Hash，下次查询重建

---

## 2. 数据库变更

`init.sql` 新增表：

```sql
CREATE TABLE `admission_log` (
    `id`               BIGINT AUTO_INCREMENT PRIMARY KEY,
    `patient_id`       BIGINT NOT NULL COMMENT '患者ID',
    `doctor_id`        BIGINT NOT NULL COMMENT '医生ID',
    `chief_complaint`  VARCHAR(500) COMMENT '主诉',
    `visit_time`       DATETIME COMMENT '就诊时间',
    `created_at`       DATETIME DEFAULT CURRENT_TIMESTAMP,
    `updated_at`       DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) COMMENT '接诊记录';

CREATE TABLE `drug` (
    `id`             BIGINT AUTO_INCREMENT PRIMARY KEY,
    `name`           VARCHAR(100) NOT NULL COMMENT '药品名称',
    `specification`  VARCHAR(100) COMMENT '规格',
    `unit`           VARCHAR(20) COMMENT '单位',
    `manufacturer`   VARCHAR(100) COMMENT '生产厂家',
    `created_at`     DATETIME DEFAULT CURRENT_TIMESTAMP,
    `updated_at`     DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) COMMENT '药品目录';
```

---

## 3. 遇到的问题及解决方案

### 问题 1：`@Controller` vs `@RestController`

**现象**：`@Controller("/api/patients")` 写法和 `@RestController` 混淆。

**原因**：`@Controller` 用于返回视图（HTML），不能自动把对象转 JSON。`@RestController` = `@Controller` + `@ResponseBody`，用于 REST API。而且 `@Controller` 的括号参数是 bean 名称，不是 URL 路径。

**解决**：
```java
// 错误
@Controller("/api/patients")

// 正确
@RestController
@RequestMapping("/api/patients")
```

### 问题 2：MyBatis-Plus Mapper 泛型错误

**现象**：`public interface PatientMapper extends BaseMapper<PatientMapper>` 编译通过但运行报错。

**原因**：`BaseMapper<T>` 的泛型参数应该是**实体类**（`Patient`），不是 Mapper 自己。

**解决**：
```java
// 错误
public interface PatientMapper extends BaseMapper<PatientMapper>

// 正确
public interface PatientMapper extends BaseMapper<Patient>
```

### 问题 3：Redis 双重序列化

**现象**：手动用 `ObjectMapper.writeValueAsString()` 转 JSON，再通过 `RedisTemplate` 存储时，
          `Jackson2JsonRedisSerializer` 又序列化一次，导致 Redis 中存的是被双层包装的 JSON。

**原因**：`RedisTemplate` 配置了 `Jackson2JsonRedisSerializer`，它会自动把 value 序列化。
          手动转 JSON 字符串后再存，字符串本身又被当成对象序列化一次。

**解决**：两种方案——

| 方案 | 做法 | 适用场景 |
|:---|:---|:---|
| A. StringRedisTemplate | 手动 JSON，绕开序列化器 | 简单，可控 |
| B. RedisTemplate 直接存对象 | 不手动转 JSON，对象丢给 RedisTemplate | 利用配置，代码更简洁 |

**最终选择方案 B**：利用已配置的 `Jackson2JsonRedisSerializer`，直接把 Java 对象存入 Redis：

```java
// 存 —— 直接传对象
redisTemplate.opsForValue().set(key, patientList, 5, TimeUnit.MINUTES);

// 取 —— 强制转换
List<Patient> records = (List<Patient>) redisTemplate.opsForValue().get(key);
```

### 问题 4：LocalDateTime 序列化报错

**现象**：`RedisTemplate` 在序列化/反序列化 `Patient`、`Drug` 等实体时，
         遇到 `LocalDateTime` 字段抛 `InvalidDefinitionException`。

**原因**：`RedisConfig` 中 `ObjectMapper` 没有注册 `JavaTimeModule`，
         Jackson 默认不认识 Java 8 时间类型。

**解决**：在 `RedisConfig.java` 的 `ObjectMapper` 配置中添加：

```java
om.registerModule(new JavaTimeModule());
```

位置：`activDefaultTyping(...)` 之后，创建 `Jackson2JsonRedisSerializer` 之前。

### 问题 5：Redis KEYS 模式匹配缺少通配符

**现象**：`clearSearchCache()` 无法删除缓存 key。

**原因**：`redisTemplate.keys("patient:search:")` 只会精确匹配 key 名就是 `patient:search:` 的那个，
         不会匹配 `patient:search:张三:1`。

**解决**：
```java
// 错误
redisTemplate.keys("patient:search:");

// 正确
redisTemplate.keys("patient:search:*");
```

### 问题 6：`createdAt` 和 `visitTime` 混淆

**现象**：`AdmissionLogService.createAdmission()` 中手动设置了 `createdAt`，而忘了设置 `visitTime`。

**原因**：`createdAt` 由 `@TableField(fill = FieldFill.INSERT)` 的 `MetaObjectHandler` 自动填充，
         不需要手动设置。应该设置的是业务字段 `visitTime`。

**解决**：
```java
// 错误
admissionLog.setCreatedAt(LocalDateTime.now());

// 正确
admissionLog.setDoctorId(doctorId);
admissionLog.setVisitTime(LocalDateTime.now());
```

---

## 4. MyBatis-Plus 知识点

| 知识点 | 说明 | 示例 |
|:---|:---|:---|
| `@TableLogic` | 逻辑删除，DELETE 自动转 UPDATE | `Patient` 的 `deleted` 字段 |
| `@TableField(fill = ...)` | 自动填充时间 | `createdAt`、`updatedAt` |
| `MetaObjectHandler` | 自动填充处理器 | `MyBatisPlusConfig` 中配置 |
| `LambdaQueryWrapper` | 类型安全的查询条件 | `wrapper.like(Patient::getName, keyword)` |
| `PaginationInnerInterceptor` | 分页插件 | `MyBatisPlusConfig` 中配置 |
| `BaseMapper<T>` | 泛型必须是实体类 | `BaseMapper<Patient>` |
| `selectPage(Page, Wrapper)` | 分页查询 | `patientMapper.selectPage(new Page<>(1,10), wrapper)` |

---

## 5. Redis 知识点

| 知识点 | 说明 | 使用位置 |
|:---|:---|:---|
| Cache-Aside 模式 | 读缓存 → 未命中查 DB → 写回缓存；写 DB → 删缓存 | PatientService |
| `RedisTemplate` + Jackson 序列化 | 直接存 Java 对象，自动 JSON 序列化 | RedisConfig |
| `JavaTimeModule` | 让 Jackson 支持 LocalDateTime | RedisConfig |
| `activateDefaultTyping` | 存 `@class` 字段，反序列化时知道类型 | RedisConfig |
| Hash 操作 | `opsForHash().entries()` / `putAll()` | DrugService |
| `KEYS pattern` | 通配符模式匹配 | `redisTemplate.keys("patient:search:*")` |
| TTL | 过期时间，防止内存溢出 | `expire(key, 5, TimeUnit.MINUTES)` |

---

## 6. 当前 Redis Key 全景

| Key | 结构 | TTL | 说明 |
|:---|:---|:---|:---|
| `token:{userId}` | String | 2h | JWT Token 会话 |
| `blacklist:{token}` | String | Token 剩余有效期 | 登出黑名单 |
| `patient:search:{keyword}:{page}` | String (JSON List) | 5min | 患者搜索缓存 |
| `drug:cache` | Hash (field=drugId) | 30min | 药品全量缓存 |

---

## 7. Day 2 vs 原计划对照

| 原计划任务 | 状态 | 备注 |
|:---|:---|:---|
| F-01 前端初始化 | ❌ 未做 | 后端优先 |
| F-02 API 封装 + 布局 | ❌ 未做 | 后端优先 |
| C-01 患者管理 | ✅ | 含 Redis 搜索缓存 |
| C-02 接诊挂号 | ✅ | doctorId 从 Token 取 |
| P-02 药品目录 | ✅ | 含 Redis Hash 缓存 |
