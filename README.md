# 简易诊所管理系统

基于 Spring Boot 3 + MyBatis-Plus + Redis 的后端项目，实现完整的诊所诊疗闭环：**挂号 → 接诊 → 病历 → 处方 → 收费 → 发药**。

---

## 1. 技术栈

| 层级 | 技术 | 版本 |
|:---|:---|:---|
| 后端框架 | Spring Boot | 3.3.6 |
| ORM | MyBatis-Plus | 3.5.5 |
| 数据库 | MySQL | 8.0 |
| 缓存/队列/限流 | Redis | 7.x（Lettuce 客户端） |
| 认证 | JWT + BCrypt | jjwt 0.12.5 |
| 构建工具 | Gradle | 8.x |
| JDK | Java | 17+ |
| 其他 | Lombok | 1.18.34 |

---

## 2. 项目结构

```
clinic-project1
├── clinic-common     # 公共模块：Result、异常、JWT、Redis配置、拦截器、枚举
├── clinic-auth       # 认证模块：用户注册/登录/登出
├── clinic-core       # 医生端：患者、接诊、病历、处方
├── clinic-pharmacy   # 药房端：药品、库存、收费、发药
├── clinic-web        # 启动模块：Spring Boot 入口
└── sql/init.sql      # 建库建表脚本
```

---

## 3. 环境依赖

| 依赖 | 说明 |
|:---|:---|
| JDK 17+ | 编译运行 |
| MySQL 8.0 | 持久化存储 |
| Redis 7.x | 缓存/队列/限流 |
| Gradle | 或用 IDEA 内置 Gradle |

---

## 4. 启动步骤

### 4.1 准备数据库

1. 启动 MySQL 和 Redis
2. 执行建表脚本：
   ```bash
   mysql -u root -p < sql/init.sql
   ```

### 4.2 修改配置

编辑 `clinic-web/src/main/resources/application.yml`：

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/clinic?...   # 改成你的 MySQL 地址
    username: root                                 # 改成你的账号
    password: 123456                               # 改成你的密码
  data:
    redis:
      url: redis://:000000@192.168.88.101:6379     # 改成你的 Redis 地址和密码
```

### 4.3 启动

```bash
# 方式一：命令行
gradle :clinic-web:bootRun

# 方式二：IDEA
运行 clinic-web 模块的 ClinicApplication 类
```

启动成功后，服务跑在 `http://localhost:8080`。

---

## 5. 功能概览

| 模块 | 角色 | 功能 |
|:---|:---|:---|
| 认证 | 所有人 | 注册、登录、登出 |
| 患者管理 | 医生 | 增删改查 + 模糊搜索 + 分页 |
| 接诊挂号 | 医生 | 创建接诊、查患者历次接诊 |
| 电子病历 | 医生 | 病历书写、历史病历（逻辑删除） |
| 开具处方 | 医生 | 开处方（多药品）、推入待发药队列 |
| 药品目录 | 药房 | 药品增删改查 |
| 库存管理 | 药房 | 批次入库、过期预警 |
| 收费管理 | 药房 | 收费、退费、查询 |
| 发药确认 | 药房 | 从队列消费、扣库存 |

### 角色权限

| 角色 | 标识 | 权限范围 |
|:---|:---|:---|
| 医生 | DOCTOR | 患者、接诊、病历、处方 |
| 药房人员 | PHARMACIST | 药品、库存、收费、发药、待发药查询 |
| 管理员 | ADMIN | 所有接口 |

---

## 6. API 接口清单

> 除注册登录外，所有接口需带请求头：`Authorization: Bearer <token>`

### 认证 `/api/auth`

| 方法 | 路径 | 说明 |
|:---|:---|:---|
| POST | `/api/auth/register` | 注册 |
| POST | `/api/auth/login` | 登录 |
| POST | `/api/auth/logout` | 登出 |

### 患者 `/api/patients`

| 方法 | 路径 | 说明 |
|:---|:---|:---|
| POST | `/api/patients` | 新增 |
| GET | `/api/patients?keyword=张&page=1&size=10` | 分页搜索 |
| GET | `/api/patients/{id}` | 查单个 |
| PUT | `/api/patients/{id}` | 编辑 |
| DELETE | `/api/patients/{id}` | 删除 |

### 接诊 `/api/admissions`

| 方法 | 路径 | 说明 |
|:---|:---|:---|
| POST | `/api/admissions` | 创建接诊 |
| GET | `/api/admissions?patientId=1` | 查患者历次接诊 |

### 病历 `/api/dossiers`

| 方法 | 路径 | 说明 |
|:---|:---|:---|
| POST | `/api/dossiers` | 创建病历 |
| GET | `/api/dossiers?admissionId=1` | 按接诊查 |
| GET | `/api/dossiers/patient/{patientId}` | 查历史病历 |
| PUT | `/api/dossiers/{id}` | 编辑 |
| DELETE | `/api/dossiers/{id}` | 逻辑删除 |

### 处方 `/api/prescriptions`

| 方法 | 路径 | 说明 |
|:---|:---|:---|
| POST | `/api/prescriptions` | 开处方（带药品明细） |
| GET | `/api/prescriptions` | 查全部 |
| GET | `/api/prescriptions/{id}` | 查单个 + 明细 |
| GET | `/api/prescriptions/pending` | 查待发药队列（药房） |

### 药品 `/api/drugs`

| 方法 | 路径 | 说明 |
|:---|:---|:---|
| POST | `/api/drugs` | 新增 |
| GET | `/api/drugs` | 查全部 |
| GET | `/api/drugs/{id}` | 查单个 |
| PUT | `/api/drugs/{id}` | 编辑 |
| DELETE | `/api/drugs/{id}` | 删除 |

### 库存 `/api/stock`

| 方法 | 路径 | 说明 |
|:---|:---|:---|
| POST | `/api/stock/in` | 入库 |
| GET | `/api/stock/drug/{drugId}` | 查某药品批次 |
| GET | `/api/stock/expiring?days=30` | 查 N 天内到期 |

### 收费 `/api/pay`

| 方法 | 路径 | 说明 |
|:---|:---|:---|
| POST | `/api/pay` | 收费 |
| PUT | `/api/pay/{id}/refund` | 退费 |
| GET | `/api/pay` | 查全部 |
| GET | `/api/pay/{id}` | 查单个 |

### 发药 `/api/dispense`

| 方法 | 路径 | 说明 |
|:---|:---|:---|
| POST | `/api/dispense/{prescriptionId}` | 确认发药 |

---

## 7. Redis Key 设计清单

| Key | 结构 | TTL | 说明 |
|:---|:---|:---|:---|
| `token:{userId}` | String | 2h | JWT Token 会话 |
| `blacklist:{token}` | String | Token 剩余有效期 | 登出黑名单 |
| `patient:search:{keyword}:{page}` | String(JSON) | 5min | 患者搜索缓存 |
| `drug:cache` | Hash | 30min | 药品目录缓存 |
| `prescription:pending` | List | 无（业务清理） | 待发药处方队列 |
| `stock:expiring` | ZSet | 无（业务清理） | 库存过期预警 |
| `pay:{recordId}` | String(JSON) | 1h | 收费记录缓存 |
| `login:limit:{phone}` | String(计数器) | 10min | 登录限流 |

---

## 8. 开发文档

| 文档 | 说明 |
|:---|:---|
| 诊所平台requirements-侯昱吉.md | 需求规格说明书 |
| 诊所平台task-侯昱吉.md | 分阶段任务分解 |
| 诊所平台一周开发计划.md | 一周开发计划 |
| 诊所平台day2-开发总结-侯昱吉.md | Day 2 开发总结 |
| 诊所平台day3-开发总结-侯昱吉.md | Day 3 开发总结 |
| 诊所平台day4-开发总结-侯昱吉.md | Day 4 开发总结 |
| 诊所平台day5-开发总结-侯昱吉.md | Day 5 开发总结 |
