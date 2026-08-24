# Docker 实操 + 理解（详细版）

> 边写配置边理解概念，用你诊所项目的真实场景（后端 Spring Boot + MySQL + Redis + RabbitMQ）。

---

## 第 0 部分：Docker 到底解决什么问题

### 一个真实问题

你在 IDEA 里开发，项目跑得好好的。但换一台电脑，或者部署到服务器，经常遇到：

```
"我这能跑啊，你那怎么不行？"
"环境不对，JDK 版本不对，MySQL 没装..."
```

**根本原因**：应用依赖环境（JDK、数据库、中间件），环境不一致就出问题。

### Docker 的解法

把「应用 + 依赖 + 环境」**打包成一个整体**，在任何装了 Docker 的机器上都能跑。

```
传统：代码发过去 → 对方装 JDK → 装 MySQL → 装 Redis → 各种配置 → 才能跑
Docker：镜像发过去 → docker run → 直接跑（环境都在镜像里）
```

---

## 第 1 部分：镜像 Image 和 容器 Container（最核心）

### 用集装箱类比

| 概念 | 类比 | 特点 |
|:---|:---|:---|
| **镜像 Image** | 集装箱设计图 | 只读模板，打包了应用+环境 |
| **容器 Container** | 实际跑的集装箱 | 镜像的运行实例 |

### 理解镜像

**镜像 = 一个打包好的「模板」，里面包含运行应用所需的一切。**

比如 `openjdk:17` 这个镜像，就是别人打包好的「装了 JDK 17 的环境模板」。

**实操理解**：你本地的 jar 包要跑，需要 JDK。镜像就是把「JDK + jar 包」打包成一个模板。

### 理解容器

**容器 = 从镜像创建出来的「运行实例」。**

```
镜像（模板） → docker run → 容器（跑起来）
```

一个镜像能创建多个容器，就像一张设计图能造多个集装箱。

### 两者的关系（面试必考）

```
镜像：静态的、只读的模板
容器：动态的、运行中的实例
关系：docker run 镜像名 → 创建容器
```

---

## 第 2 部分：Dockerfile —— 怎么构建镜像

### 问题：镜像从哪来？

两种来源：
1. **拉现成的**：`docker pull mysql`，用别人打包好的
2. **自己构建**：写 Dockerfile，把「自己的应用」打包成镜像

### Dockerfile 是什么

**Dockerfile = 构建镜像的「说明书」**，声明式描述：基于什么、复制什么、启动时干嘛。

### 实操：给你后端写 Dockerfile

```dockerfile
FROM openjdk:17-jdk-slim
COPY clinic-web/build/libs/clinic-web-*.jar app.jar
ENTRYPOINT ["java", "-jar", "/app.jar"]
```

### 逐行理解（边写边懂）

#### 第 1 行：FROM —— 基于什么基础镜像

```dockerfile
FROM openjdk:17-jdk-slim
```

**意思**：基于「已经装好 JDK 17 的模板」来构建。

**理解**：就像做菜，`FROM` 是"我先买一份半成品食材"，`openjdk:17` 就是"已经装好 JDK 的半成品"。

**类比**：
```
openjdk:17 = 别人打包好的"装了 JDK 的箱子"
FROM = 我基于这个箱子，往里加我的东西
```

#### 第 2 行：COPY —— 把文件复制进镜像

```dockerfile
COPY clinic-web/build/libs/clinic-web-*.jar app.jar
```

**意思**：把你本地编译出的 jar 包，复制进镜像，改名 `app.jar`。

**理解**：
- 左边：本地 jar 的路径（`clinic-web/build/libs/xxx.jar`）
- 右边：镜像里叫 `app.jar`

**类比**：把「你的菜」放进「半成品的箱子里」。

#### 第 3 行：ENTRYPOINT —— 容器启动时执行什么

```dockerfile
ENTRYPOINT ["java", "-jar", "/app.jar"]
```

**意思**：容器启动时，自动执行 `java -jar /app.jar` 启动你的应用。

**类比**：箱子打开后，自动执行的「烹饪步骤」。

### 三行总结

| 命令 | 作用 | 类比 |
|:---|:---|:---|
| FROM | 基于什么基础镜像 | 买半成品食材 |
| COPY | 复制文件进镜像 | 放入你的菜 |
| ENTRYPOINT | 启动命令 | 烹饪步骤 |

---

## 第 3 部分：构建镜像 + 运行容器（命令实操）

### 第 1 步：编译出 jar 包

```bash
gradle :clinic-web:bootJar
```

生成 `clinic-web/build/libs/clinic-web-1.0.jar`

### 第 2 步：构建镜像

```bash
docker build -t clinic-app .
```

**拆解**：
- `docker build` = 构建镜像
- `-t clinic-app` = 给镜像起名叫 clinic-app
- `.` = 用当前目录的 Dockerfile

**结果**：生成了一个叫 `clinic-app` 的镜像。

### 第 3 步：运行容器

```bash
docker run -d -p 8080:8080 --name clinic clinic-app
```

**拆解**：
- `docker run` = 从镜像创建容器并运行
- `-d` = 后台运行
- `-p 8080:8080` = 端口映射（后面讲）
- `--name clinic` = 容器起名叫 clinic
- `clinic-app` = 用哪个镜像

**结果**：一个叫 clinic 的容器在跑你的应用。

### 关键理解：build 和 run 的区别

```
docker build → 造镜像（模板）       ← 只做一次
docker run   → 创建容器（运行实例）  ← 可多次，每次新容器
```

**类比**：
- `build` = 造集装箱（做一次）
- `run` = 用集装箱装货跑起来（可多次）

---

## 第 4 部分：端口映射 —— 怎么访问容器

### 问题：容器是隔离的

容器有自己的网络，**外面访问不到容器里的应用**。

你的后端跑在容器的 8080 端口，但你直接访问 `localhost:8080` 是访问不到容器的。

### 解决：端口映射

```bash
docker run -p 8080:8080 clinic-app
             ↑      ↑
           宿主机  容器
```

**意思**：把「宿主机的 8080 端口」接到「容器的 8080 端口」，这样访问宿主机的 8080 就等于访问容器的 8080。

### 类比

```
容器 = 一个封闭的房间（应用在里面）
端口映射 = 在墙上开一扇门，门外(宿主机)到门内(容器)
-p 8080:8080 = 门外的 8080 号门，通向门内的 8080 号门
```

### 为什么需要

> 容器隔离，外面访问不到。端口映射把宿主机端口接到容器端口，外面才能访问容器里的应用。

---

## 第 5 部分：数据卷 Volume —— 数据持久化

### 问题：容器删了数据就没了

```bash
docker run mysql    # 启动 MySQL 容器，存了一堆数据
docker rm mysql     # 删除容器
# 数据全没了！❌
```

容器的文件系统是临时的，容器删了，里面的数据（数据库数据）就没了。

### 解决：数据卷

把「容器里的数据」存到「宿主机」，容器删了数据还在。

```yaml
volumes:
  - ./data:/var/lib/mysql
     ↑         ↑
   宿主机    容器里 MySQL 存数据的地方
```

**意思**：容器里 MySQL 的 `/var/lib/mysql`（数据目录），映射到宿主机的 `./data` 目录。容器删了，`./data` 里的数据还在。

### 类比

```
容器 = 临时帐篷（删了就没）
数据卷 = 把贵重物品存到仓库（宿主机），帐篷删了东西还在
```

---

## 第 6 部分：docker-compose —— 编排多个容器

### 问题：一个应用需要多个服务

你的项目需要：
```
后端（Spring Boot）+ MySQL + Redis + RabbitMQ
```

四个服务，一个个 `docker run` 太麻烦。

### 解决：docker-compose

用一个 yaml 文件定义所有服务，一条命令全部启动。

### 实操：给你的项目写 docker-compose.yml

```yaml
version: '3.8'
services:
  mysql:
    image: mysql:8.0                    # 用现成的 MySQL 镜像
    environment:
      MYSQL_ROOT_PASSWORD: root123      # 环境变量（密码）
    ports:
      - "3306:3306"                     # 端口映射
    volumes:
      - ./sql:/docker-entrypoint-initdb.d  # 初始化 SQL 脚本

  redis:
    image: redis:7-alpine               # 用现成的 Redis 镜像
    command: redis-server --requirepass 000000   # 启动命令（设密码）
    ports:
      - "6379:6379"

  rabbitmq:
    image: rabbitmq:3-management        # RabbitMQ 带管理界面
    ports:
      - "5672:5672"                     # 消息端口
      - "15672:15672"                   # 管理界面端口

  app:
    build: .                            # 用自己的 Dockerfile 构建后端
    ports:
      - "8080:8080"
    depends_on:                         # 依赖顺序：数据库先起
      - mysql
      - redis
      - rabbitmq
```

### 逐项理解

| 配置 | 作用 | 对应概念 |
|:---|:---|:---|
| `image` | 用现成的镜像 | 镜像（拉别人的） |
| `build: .` | 用自己的 Dockerfile 构建 | 镜像（自己构建） |
| `ports` | 端口映射 | 端口映射 |
| `volumes` | 数据持久化 | 数据卷 |
| `depends_on` | 依赖顺序 | 先起数据库再起应用 |

### 一键启动

```bash
docker-compose up -d    # 一键启动四个容器
docker-compose down     # 一键停止删除
```

---

## 第 7 部分：完整流程串起来

```
① 写 Dockerfile（描述后端镜像怎么构建）
② 写 docker-compose.yml（描述四个服务怎么编排）
③ docker-compose up -d（一键启动）
   ├─ 拉 mysql 镜像 → 创建 MySQL 容器
   ├─ 拉 redis 镜像 → 创建 Redis 容器
   ├─ 拉 rabbitmq 镜像 → 创建 RabbitMQ 容器
   └─ build 后端镜像 → 创建后端容器
④ 访问 localhost:8080（端口映射到后端容器）
```

---

## 第 8 部分：高频面试问题 + 答案

### Q1: 镜像和容器的区别？
> 镜像是只读的模板，容器是镜像的运行实例。一个镜像能创建多个容器。

### Q2: Docker 和虚拟机的区别？
> 虚拟机是完整的操作系统，重、慢。Docker 容器共享宿主机内核，只隔离应用层，轻、快、秒级启动。

### Q3: 端口映射干嘛的？
> 容器隔离外面访问不到，端口映射把宿主机端口接到容器端口。

### Q4: 数据卷为什么需要？
> 容器删了数据就没了，数据卷把数据存到宿主机实现持久化。

### Q5: docker-compose 是什么？
> 编排工具，一个 yaml 定义多个容器，一条命令一键启动。

### Q6: Dockerfile 里 FROM、COPY、ENTRYPOINT 分别干嘛？
> FROM 指定基础镜像，COPY 复制文件进镜像，ENTRYPOINT 指定启动命令。

---

## 第 9 部分：一句话总结 Docker

> Docker 把应用和依赖打包成**镜像**（设计图），从镜像创建**容器**（运行实例）跑起来。Dockerfile 描述怎么构建镜像，docker-compose 编排多个容器。核心价值是**环境一致性**——任何装 Docker 的机器都能跑。
