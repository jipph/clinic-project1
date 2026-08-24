# PrescriptionService 详解（处方业务全链路）

> 处方是系统最核心、跨模块最多的业务。从医生开方，到药房发药，涉及 Redis、RabbitMQ、多个实体和 DTO。

---

## 1. 涉及的所有组件

| 类型 | 组件 | 位置 |
|:---|:---|:---|
| 实体 | Prescription（处方主表） | clinic-core |
| 实体 | PrescriptionDrug（处方明细） | clinic-core |
| DTO | CreatePrescriptionRequest | clinic-core |
| Mapper | PrescriptionMapper、PrescriptionDrugMapper | clinic-core |
| Service | PrescriptionService | clinic-core |
| Controller | PrescriptionController | clinic-core |
| 中间件 | Redis（待发药队列） | — |
| 中间件 | RabbitMQ（异步通知） | — |
| 药房消费 | DispenseService（发药） | clinic-pharmacy |

---

## 2. 涉及的实体

### Prescription（处方主表）

```java
@TableName("prescription")
public class Prescription {
    private Long id;
    private Long admissionId;   // 关联接诊
    private Long dossierId;     // 关联病历
    private Long doctorId;      // 医生
    private String status;      // PENDING（待发药）/ DISPENSED（已发药）
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
```

### PrescriptionDrug（处方明细）

```java
@TableName("prescription_drug")
public class PrescriptionDrug {
    private Long id;
    private Long prescriptionId;   // 关联主表（外键）
    private Long drugId;           // 药品
    private BigDecimal dosage;     // 单次剂量
    private String frequency;      // 频次（tid=每天3次）
    private Integer days;          // 天数
}
```

**关系**：`prescription` 1 ── N `prescription_drug`（一拖多，主从表）

---

## 3. DTO：CreatePrescriptionRequest

```java
@Data
public class CreatePrescriptionRequest {
    private Long admissionId;
    private Long dossierId;
    private List<PrescriptionDrug> drugs;   // 药品明细列表
}
```

**为什么用 DTO**：前端提交的是「主表字段 + 明细列表」的组合结构，不是单纯的实体。DTO 专门承接这个请求体。

---

## 4. Controller：PrescriptionController

```java
@RequireRole({"DOCTOR", "ADMIN"})
@RestController
@RequestMapping("/api/prescriptions")
public class PrescriptionController {

    @PostMapping
    public Result<?> create(@RequestHeader("Authorization") String authHeader,
                            @RequestBody CreatePrescriptionRequest request) {
        // 1. doctorId 从 token 取（不信任前端）
        String token = authHeader.substring(7);
        Long doctorId = Long.valueOf(jwtUtil.getUserId(token));

        // 2. 组装 Prescription 主表
        Prescription prescription = new Prescription();
        prescription.setAdmissionId(request.getAdmissionId());
        prescription.setDossierId(request.getDossierId());
        prescription.setDoctorId(doctorId);

        // 3. 调 Service
        prescriptionService.createPrescription(prescription, request.getDrugs());
        return Result.ok("处方创建成功");
    }
}
```

**关键**：doctorId 从 JWT token 解析，不由前端传，防止伪造医生身份。

---

## 5. 核心方法：createPrescription

```java
public void createPrescription(Prescription prescription, List<PrescriptionDrug> drugs) {
    // ① 设初始状态
    prescription.setStatus("PENDING");

    // ② 插主表（拿到自增 ID）
    prescriptionMapper.insert(prescription);

    // ③ 循环插明细表（关联主表 ID）
    for (PrescriptionDrug d : drugs) {
        d.setPrescriptionId(prescription.getId());  // 关键：关联刚插入的主表 ID
        prescriptionDrugMapper.insert(d);
    }

    // ④ 推 Redis 待发药队列（药房查询用）
    redisTemplate.opsForList().leftPush("prescription:pending", prescription.getId().toString());

    // ⑤ 发 RabbitMQ 消息（异步通知药房）
    rabbitTemplate.convertAndSend(
        RabbitMQConfig.PRESCRIPTION_EXCHANGE,
        RabbitMQConfig.PRESCRIPTION_ROUTING_KEY,
        prescription.getId().toString()
    );
}
```

### 五个步骤解析

| 步骤 | 做什么 | 技术点 |
|:---|:---|:---|
| ①②③ | 一拖多插入 | 先插主表拿 ID，明细表关联主表 ID |
| ④ | 推待发药队列 | Redis List（药房查列表） |
| ⑤ | 异步通知 | RabbitMQ（解耦 + 异步） |

---

## 6. 其他方法

### getPendingList（查待发药）

```java
public List<Prescription> getPendingList() {
    // 从 Redis List 读所有待发药处方 ID
    List<Object> ids = redisTemplate.opsForList().range("prescription:pending", 0, -1);
    if (ids == null || ids.isEmpty()) return List.of();
    // 转 Long 批量查
    List<Long> idList = ids.stream().map(o -> Long.valueOf(o.toString())).toList();
    return prescriptionMapper.selectBatchIds(idList);
}
```

**注意**：这个方法在 PrescriptionService 里，但药房端（DispenseService）还做了一个增强版 getPendingList——联查医生姓名、患者姓名、药品明细（返回 VO）。两个方法并存，药房用的是增强版。

### getById（查单个 + 明细）

```java
public Map<String,Object> getById(Long id) {
    Prescription prescription = prescriptionMapper.selectById(id);
    List<PrescriptionDrug> drugs = prescriptionDrugMapper.selectList(查 prescriptionId);
    Map<String,Object> result = new HashMap<>();
    result.put("prescription", prescription);
    result.put("drugs", drugs);
    return result;
}
```

---

## 7. 完整链路：开方 → 发药

```
【医生端】
前端 Prescription.vue（选患者 + 药品）
    ↓ POST /api/prescriptions
CreatePrescriptionRequest DTO 接收
    ↓
PrescriptionController.create（doctorId 从 token 取）
    ↓
PrescriptionService.createPrescription
    ├─ 插 prescription 主表
    ├─ 插 prescription_drug 明细（一拖多）
    ├─ Redis List 推待发药队列
    └─ RabbitMQ 发消息

【药房端】
RabbitMQ 消费者收到消息（异步提示）
    ↓
DispenseService.getPendingList（联查医生/患者/药品，展示待发药列表）
    ↓
DispenseService.confirmDispense（发药）
    ├─ FIFO 扣库存（事务）
    ├─ 改处方状态 DISPENSED
    └─ 移出 Redis 队列
```

---

## 8. 涉及中间件的作用

| 中间件 | 数据结构 | 作用 |
|:---|:---|:---|
| Redis | List `prescription:pending` | 存待发药处方 ID（药房查询） |
| RabbitMQ | Queue `prescription.queue` | 异步通知药房「有新处方」 |

**为什么两个都要**（面试常问）：
- Redis List = **存储**（药房随时查待发药列表）
- RabbitMQ = **通知**（消息消费完就没了，不能当存储）

---

## 9. 面试高频问题

**Q: 处方一拖多怎么设计？**
A: prescription 主表 + prescription_drug 明细表，主从表。创建时先插主表拿自增 ID，再循环插明细表，明细表用 prescriptionId 关联主表。

**Q: 开方后怎么通知药房？**
A: 双通道——Redis List 存待发药队列（药房查询），RabbitMQ 发消息（异步通知）。一个存一个通知，各司其职。

**Q: doctorId 怎么获取？**
A: 从 JWT token 解析，不由前端传，防止伪造医生身份。

**Q: 为什么用 DTO 而不是直接用实体？**
A: 请求体是「主表字段 + 明细列表」的组合，实体不匹配，用 CreatePrescriptionRequest 专门承接。

---

## 10. 一句话概括

> "处方是核心业务，跨模块最多。开方是一拖多的主从表插入，插完主表再插明细；开方后双通道通知药房——Redis List 存待发药队列、RabbitMQ 异步通知。药房端消费时联查医生患者药品，发药时事务 + FIFO 扣库存。"
