# 诊所管理系统 — Day 3 开发总结

> 日期：2026-08-13 | 主题：诊疗闭环 + 库存 + Redis 队列/ZSet 预警

---

## 1. 完成的任务

| 任务 ID | 任务 | 模块 | 涉及技术 |
|:---|:---|:---|:---|
| C-03 | 电子病历（Dossier） | clinic-core | MyBatis-Plus、@TableLogic 逻辑删除 |
| C-04 | 开具处方（Prescription） | clinic-core | MyBatis-Plus、Redis List 队列 |
| P-03 | 库存管理（StockBatch） | clinic-pharmacy | MyBatis-Plus、Redis ZSet 过期预警 |

### 1.1 电子病历（C-03）

| 文件 | 路径 |
|:---|:---|
| Dossier 实体 | `clinic-core/.../entity/Dossier.java` |
| DossierMapper | `clinic-core/.../mapper/DossierMapper.java` |
| DossierService | `clinic-core/.../service/DossierService.java` |
| DossierController | `clinic-core/.../controller/DossierController.java` |

**要点**：病历不可物理删除（合规要求），使用 `@TableLogic` 逻辑删除。

### 1.2 开具处方（C-04）

| 文件 | 路径 |
|:---|:---|
| Prescription 实体 | `clinic-core/.../entity/Prescription.java` |
| PrescriptionDrug 实体 | `clinic-core/.../entity/PrescriptionDrug.java` |
| PrescriptionMapper | `clinic-core/.../mapper/PrescriptionMapper.java` |
| PrescriptionDrugMapper | `clinic-core/.../mapper/PrescriptionDrugMapper.java` |
| PrescriptionService | `clinic-core/.../service/PrescriptionService.java` |
| PrescriptionController | `clinic-core/.../controller/PrescriptionController.java` |
| CreatePrescriptionRequest DTO | `clinic-core/.../dto/CreatePrescriptionRequest.java` |

**要点**：
- 处方「一拖多」：一个处方主记录 + 多个药品明细
- 创建成功后处方 ID `LPUSH` 到 Redis 队列 `prescription:pending`
- `doctorId` 从 JWT Token 提取，不由前端传入
- 用 DTO（`CreatePrescriptionRequest`）承接「主记录字段 + 药品明细列表」

### 1.3 库存管理（P-03）

| 文件 | 路径 |
|:---|:---|
| StockBatch 实体 | `clinic-pharmacy/.../entity/StockBatch.java` |
| StockBatchMapper | `clinic-pharmacy/.../mapper/StockBatchMapper.java` |
| StockBatchService | `clinic-pharmacy/.../service/StockBatchService.java` |
| StockBatchController | `clinic-pharmacy/.../controller/StockBatchController.java` |

**要点**：入库时把批次写入 Redis ZSet（score=过期时间戳），定时/按需扫描 30 天内到期批次。

---

## 2. 数据库变更

`init.sql` 新增表：

```sql
CREATE TABLE `dossier` (
    `id`            BIGINT AUTO_INCREMENT PRIMARY KEY,
    `admission_id`  BIGINT NOT NULL COMMENT '接诊ID',
    `patient_id`    BIGINT NOT NULL COMMENT '患者ID',
    `diagnosis`     TEXT COMMENT '诊断结果',
    `treatment`     TEXT COMMENT '处理意见',
    `deleted`       TINYINT DEFAULT 0 COMMENT '逻辑删除',
    `created_at`    DATETIME DEFAULT CURRENT_TIMESTAMP,
    `updated_at`    DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) COMMENT '电子病历';

CREATE TABLE `prescription` (
    `id`            BIGINT AUTO_INCREMENT PRIMARY KEY,
    `admission_id`  BIGINT NOT NULL COMMENT '接诊ID',
    `dossier_id`    BIGINT NOT NULL COMMENT '病历ID',
    `doctor_id`     BIGINT NOT NULL COMMENT '医生ID',
    `status`        VARCHAR(20) DEFAULT 'PENDING' COMMENT 'PENDING/DISPENSED',
    `created_at`    DATETIME DEFAULT CURRENT_TIMESTAMP,
    `updated_at`    DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) COMMENT '处方';

CREATE TABLE `prescription_drug` (
    `id`              BIGINT AUTO_INCREMENT PRIMARY KEY,
    `prescription_id` BIGINT NOT NULL COMMENT '处方ID',
    `drug_id`         BIGINT NOT NULL COMMENT '药品ID',
    `dosage`          DECIMAL(10,2) COMMENT '单次剂量',
    `frequency`       VARCHAR(50) COMMENT '频次(eg. tid)',
    `days`            INT COMMENT '天数',
    `created_at`      DATETIME DEFAULT CURRENT_TIMESTAMP
) COMMENT '处方药品明细';

CREATE TABLE `stock_batch` (
    `id`          BIGINT AUTO_INCREMENT PRIMARY KEY,
    `drug_id`     BIGINT NOT NULL COMMENT '药品ID',
    `batch_no`    VARCHAR(50) NOT NULL COMMENT '批号',
    `quantity`    INT NOT NULL COMMENT '库存数量',
    `expire_date` DATE COMMENT '有效期',
    `created_at`  DATETIME DEFAULT CURRENT_TIMESTAMP,
    `updated_at`  DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) COMMENT '药品库存批次';
```

---

## 3. 遇到的问题及解决方案

### 问题 1：`List<Object>` 不能赋给 `List<String>`

**现象**：`redisTemplate.opsForList().range()` 返回 `List<Object>`，直接赋值给 `List<String>` 编译报错。

**原因**：`RedisTemplate<String, Object>` 的 value 类型是 `Object`，`range()` 返回的元素类型是 `Object`，需要手动转换。

**解决**：
```java
List<Object> ids = redisTemplate.opsForList().range("prescription:pending", 0, -1);
List<Long> idList = ids.stream()
        .map(o -> Long.valueOf(o.toString()))
        .toList();
```

### 问题 2：`@GetMapping("/pending")` 被 `@GetMapping("/{id}")` 截胡

**现象**：请求 `/api/prescriptions/pending` 报 400，因为 Spring 把 `"pending"` 当成 `{id}` 去解析成 Long。

**原因**：`/{id}` 路径变量和字面量 `/pending` 冲突，Spring 按定义顺序匹配，`/{id}` 在前会截胡。

**解决**：字面量路径 `/pending` 放在变量路径 `/{id}` 之前定义。

### 问题 3：毫秒计算的整数溢出

**现象**：`days*24*60*60*1000` 当 days 较大时结果错误。

**原因**：全是 int 字面量，int 相乘溢出（超过 2147483647）。

**解决**：加 `L` 强制用 long 计算：`days * 24L * 60 * 60 * 1000`。

### 问题 4：ZSet `rangeByScore` 返回 null 导致空指针

**现象**：`stock:expiring` key 不存在时，`rangeByScore` 返回 null，直接 `.stream()` 报 NPE。

**解决**：使用前判空：
```java
if (ids == null || ids.isEmpty()) {
    return List.of();
}
```

### 问题 5：`selectOne` 查到多条报错

**现象**：`listByDrug` 用 `selectOne` 查某药品的批次，一个药品有多个批次时报错。

**原因**：`selectOne` 要求结果唯一，多条数据会抛异常。

**解决**：改用 `selectList`，返回 `List<StockBatch>`。

### 问题 6：Token 过期异常未友好处理

**现象**：Token 过期时 `ExpiredJwtException` 被兜底成 500，前端只能看控制台堆栈。

**原因**：`GlobalExceptionHandler` 只有 `BizException` 和 `Exception` 两个处理器，JWT 异常落到 `Exception` 分支。

**方案**：Day 4 用 `AuthInterceptor` 在请求进入 Controller 前拦截校验，根治此问题。

---

## 4. 新增知识点

### 4.1 Redis List（队列）

| 方法 | Redis 命令 | 说明 |
|:---|:---|:---|
| `leftPush(key, value)` | `LPUSH` | 从左侧入队 |
| `range(key, start, end)` | `LRANGE` | 取区间元素（0, -1 = 全部） |
| `remove(key, count, value)` | `LREM` | 删除指定元素（发药用） |

**场景**：医生开方 → `LPUSH` 处方ID → 药房 `LRANGE` 读取待发药队列。

### 4.2 Redis ZSet（有序集合）

| 方法 | Redis 命令 | 说明 |
|:---|:---|:---|
| `add(key, value, score)` | `ZADD` | 添加元素（value=批次ID，score=过期时间戳） |
| `rangeByScore(key, min, max)` | `ZRANGEBYSCORE` | 取 score 区间内元素 |
| `remove(key, value)` | `ZREM` | 删除元素（发药扣库存后移除） |

**场景**：库存过期预警，score 存过期时间戳，范围查询找「30 天内到期」批次。

### 4.3 LocalDate → 时间戳转换

```java
LocalDate date = LocalDate.of(2026, 9, 1);
long millis = date.atStartOfDay()                    // 当天零点
                 .toInstant(ZoneOffset.ofHours(8))    // 指定东八区
                 .toEpochMilli();                     // 转毫秒时间戳
```

**为什么**：ZSet 的 score 必须是数字，日期转时间戳才能排序和范围查询。

---

## 5. 当前 Redis Key 全景

| Key | 结构 | TTL | 说明 |
|:---|:---|:---|:---|
| `token:{userId}` | String | 2h | JWT Token 会话 |
| `blacklist:{token}` | String | Token 剩余有效期 | 登出黑名单 |
| `patient:search:{keyword}:{page}` | String (JSON List) | 5min | 患者搜索缓存 |
| `drug:cache` | Hash (field=drugId) | 30min | 药品全量缓存 |
| `prescription:pending` | List | 无（业务清理） | 待发药处方队列 |
| `stock:expiring` | ZSet (score=时间戳) | 无（业务清理） | 库存过期预警 |

---

## 6. Day 3 vs 原计划对照

| 原计划任务 | 状态 | 备注 |
|:---|:---|:---|
| C-03 电子病历 | ✅ | 含逻辑删除 |
| C-04 开具处方 | ✅ | 含 Redis List 队列 + DTO |
| P-03 库存管理 | ✅ | 含 Redis ZSet 过期预警 |
| R-03 待发药处方队列 | ✅ | `prescription:pending` |
