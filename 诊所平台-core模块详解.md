# clinic-core 模块详解（医生端业务）

> core 模块定位：**医生端业务**。患者管理、接诊挂号、电子病历、开具处方，构成「医生诊疗流程」。

---

## 1. 业务全景

```
患者管理（建患者档案）
    ↓
接诊挂号（记录主诉）
    ↓
电子病历（写诊断、处理意见）
    ↓
开具处方（选药、开方 → 通知药房）
```

---

## 2. 患者管理 Patient

### 核心功能
- 分页 + 模糊搜索（姓名/电话）
- 精确查询（姓名+电话，用于接诊时判断患者是否存在）
- 增删改查（逻辑删除）

### 关键设计：Redis 缓存（Cache-Aside）

```java
public IPage<Patient> listPatients(int page, int size, String keyword) {
    String cacheKey = "patient:search:" + keyword + ":" + page;
    // 1. 先查 Redis
    Object cached = redisTemplate.opsForValue().get(cacheKey);
    if (cached != null) return 缓存命中;
    // 2. 查 MySQL
    Page<Patient> result = patientMapper.selectPage(...);
    // 3. 写入 Redis（TTL 5 分钟）
    redisTemplate.opsForValue().set(cacheKey, result.getRecords(), 5, MINUTES);
    return result;
}
```

**写操作清缓存**：新增/编辑/删除患者后，`clearSearchCache()` 删掉所有 `patient:search:*`。

**精确查询**（checkByNameAndPhone）：
```java
wrapper.eq(Patient::getName, name)
       .eq(Patient::getPhone, phone)
       .last("LIMIT 1");   // 防止重复数据 selectOne 报错
```

### 面试点
- Cache-Aside 模式：读缓存→未命中查库→写回；写库→删缓存
- `@TableLogic` 逻辑删除：DELETE 自动转 UPDATE deleted=1
- LIMIT 1 防止 selectOne 查多条报错

---

## 3. 接诊挂号 AdmissionLog

### 核心功能
- 创建接诊（关联患者、医生、主诉）
- 查患者历次接诊

### 关键设计：doctorId 从 Token 取

```java
// Controller：从 JWT 取医生 ID，不信任前端传参
String token = authHeader.substring(7);
Long doctorId = Long.valueOf(jwtUtil.getUserId(token));
admissionService.createAdmission(admission, doctorId);

// Service：自动填就诊时间
admission.setDoctorId(doctorId);
admission.setVisitTime(LocalDateTime.now());
```

**为什么**：doctorId 不能由前端传，否则药房人员伪造请求就能冒充医生。

### 面试点
- 敏感字段（医生 ID）从 Token 取，不信任前端传参
- 查历次接诊 `orderByDesc(visitTime)` 倒序，最新的在前

---

## 4. 电子病历 Dossier

### 核心功能
- 写病历（关联接诊）
- 查病历、查患者历史病历
- 逻辑删除（合规要求不可物理删）

### 关键设计 1：逻辑删除

```java
@TableLogic
private Integer deleted;
```

**为什么**：需求明确「病历不可物理删除」（医疗合规），`@TableLogic` 让 DELETE 变成 UPDATE deleted=1，数据还在。

### 关键设计 2：防重复（有则更新，无则创建）

```java
public void saveDossier(Dossier dossier) {
    // 检查该接诊是否已有病历
    Dossier exist = dossierMapper.selectOne(查 admissionId);
    if (exist != null) {
        dossier.setId(exist.getId());
        dossierMapper.updateById(dossier);  // 已有 → 更新
    } else {
        dossierMapper.insert(dossier);      // 没有 → 创建
    }
}
```

**为什么**：一个接诊只该有一条病历，防止重复保存产生多条。

### 面试点
- 逻辑删除 vs 物理删除（合规场景）
- 有则更新无则创建（幂等设计）

---

## 5. 开具处方 Prescription

### 核心功能
- 开处方（一个处方含多种药品）
- 查处方、查待发药队列

### 关键设计 1：一拖多（主从表）

```
prescription（主表）1 ── N prescription_drug（明细表）
处方ID、医生、状态      药品ID、剂量、频次、天数
```

```java
public void createPrescription(Prescription prescription, List<PrescriptionDrug> drugs) {
    prescriptionMapper.insert(prescription);       // 主表
    for (PrescriptionDrug d : drugs) {
        d.setPrescriptionId(prescription.getId()); // 关联主表 ID
        prescriptionDrugMapper.insert(d);          // 明细表
    }
}
```

### 关键设计 2：开方后通知药房（双通道）

```java
// ① Redis List 队列（药房查待发药列表）
redisTemplate.opsForList().leftPush("prescription:pending", id);

// ② RabbitMQ 消息（异步通知药房）
rabbitTemplate.convertAndSend(exchange, routingKey, id);
```

**两个通道各司其职**：
- Redis List = 存储（药房随时查待发药）
- RabbitMQ = 通知（异步提示有新处方）

### 面试点
- 一拖多（主从表设计）
- 开方后双通道通知（Redis 存 + MQ 通知）

---

## 6. core 层的核心设计总结

| 设计 | 场景 | 技术 |
|:---|:---|:---|
| Cache-Aside | 患者搜索 | Redis 缓存 + 写删缓存 |
| 逻辑删除 | 病历/患者 | @TableLogic |
| 幂等 | 病历防重复 | 有则更新无则创建 |
| 一拖多 | 处方 + 明细 | 主从表 |
| Token 取敏感字段 | 医生 ID | JWT 解析 |
| 双通道通知 | 开方通知药房 | Redis + RabbitMQ |

---

## 7. 面试高频问题

**Q: 患者搜索怎么做的？**
A: 分页 + 模糊搜索，用 LambdaQueryWrapper 的 like 查姓名/电话。带 Redis 缓存（Cache-Aside），key 是 patient:search:{keyword}:{page}，TTL 5 分钟，写操作后删缓存保证一致性。

**Q: 病历为什么用逻辑删除？**
A: 医疗合规要求病历不可物理删除，用 @TableLogic 让 DELETE 转成 UPDATE deleted=1，数据保留可追溯。

**Q: 处方一拖多怎么设计的？**
A: prescription 主表 + prescription_drug 明细表，主从表关系。创建时先插主表拿 ID，再循环插明细表，明细表关联主表 ID。

**Q: 医生 ID 怎么获取？**
A: 从 JWT token 解析，不由前端传参，防止伪造身份。

---

## 8. 一句话概括 core 层

> "core 层是医生端业务：患者管理（带 Redis 缓存）、接诊挂号（医生 ID 从 token 取）、电子病历（逻辑删除 + 防重复）、开具处方（一拖多 + 双通道通知药房）。核心是诊疗流程的闭环，以及缓存一致性、幂等、主从表这些设计。"
