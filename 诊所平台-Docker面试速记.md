# Docker 面试速记（通俗版）

> 用「集装箱」类比理解 Docker，面试够用。

---

## 1. 核心概念（集装箱类比）

| 概念 | 类比 | 说明 |
|:---|:---|:---|
| **镜像 Image** | 集装箱设计图 | 只读模板，打包了应用+依赖+环境 |
| **容器 Container** | 实际运行的集装箱 | 镜像的运行实例，可启动/停止/删除 |
| **Dockerfile** | 造集装箱的说明书 | 声明式描述镜像怎么构建 |
| **端口映射** | 集装箱的门 | 宿主机端口 → 容器端口 |
| **数据卷 Volume** | 保险箱 | 数据持久化，容器删了数据还在 |
| **docker-compose** | 一键启动多个集装箱 | 编排多个容器 |

---

## 2. Docker 是什么（一句话）

> Docker 是容器化技术，把应用和依赖打包成**镜像**，从镜像创建**容器**运行，解决「在我电脑能跑，你电脑不行」的环境一致性问题。

---

## 3. 高频面试问题

### Q: 镜像和容器的区别？

> 镜像是只读的模板，容器是镜像的运行实例。一个镜像能创建多个容器，就像一张设计图能造很多个集装箱。

### Q: Docker 和虚拟机的区别？⭐⭐（最常问）

| | Docker 容器 | 虚拟机 |
|:---|:---|:---|
| 隔离级别 | 进程级（共享宿主机内核） | 硬件级（每个有自己的操作系统） |
| 大小 | 几十 MB | 几个 GB |
| 启动速度 | 秒级 | 分钟级 |
| 性能 | 接近原生 | 有损耗 |

> Docker 容器共享宿主机内核，只隔离应用层，所以轻、快。虚拟机是完整的操作系统，重、慢。

### Q: 端口映射干嘛的？

> 容器是隔离的，外面访问不到。`-p 8080:8080` 把宿主机 8080 端口接到容器 8080 端口，外面才能访问容器里的应用。

### Q: 数据卷为什么需要？

> 容器删了，容器里的数据就没了。数据卷把数据存到宿主机，容器删了数据还在，实现持久化。

### Q: docker-compose 是什么？

> 编排工具，用一个 yaml 文件定义多个容器，一条命令 `docker-compose up -d` 一键启动所有容器。

---

## 4. 常见命令

| 命令 | 作用 |
|:---|:---|
| `docker build -t 名字 .` | 用 Dockerfile 构建镜像 |
| `docker run -d -p 8080:8080 镜像名` | 运行容器 |
| `docker ps` | 看运行中的容器 |
| `docker images` | 看本地镜像 |
| `docker stop/start/rm 容器名` | 停止/启动/删除容器 |
| `docker-compose up -d` | 一键启动所有服务 |
| `docker-compose down` | 停止并删除所有服务 |

---

## 5. 结合项目：docker-compose 解读

```yaml
version: '3.8'
services:
  mysql:
    image: mysql:8.0              # 用现成的 MySQL 镜像
    environment:
      MYSQL_ROOT_PASSWORD: root123
    ports:
      - "3306:3306"               # 端口映射
    volumes:
      - ./sql:/docker-entrypoint-initdb.d   # 初始化 SQL

  redis:
    image: redis:7-alpine
    command: redis-server --requirepass 000000
    ports:
      - "6379:6379"

  rabbitmq:
    image: rabbitmq:3-management
    ports:
      - "5672:5672"
      - "15672:15672"             # 管理界面端口

  app:
    build: .                      # 用自己的 Dockerfile 构建后端
    ports:
      - "8080:8080"
    depends_on:                   # 依赖顺序
      - mysql
      - redis
      - rabbitmq
```

### 逐项理解

| 配置 | 作用 |
|:---|:---|
| `image` | 用现成的镜像（mysql/redis/rabbitmq） |
| `build: .` | 用自己的 Dockerfile 构建后端 |
| `ports` | 宿主机:容器 端口映射 |
| `depends_on` | 先起数据库，再起应用 |
| `volumes` | SQL 初始化脚本 + 数据持久化 |

---

## 6. 面试话术模板

**被问「项目里 Docker 怎么用的」：**

> "我写了 Dockerfile 和 docker-compose.yml，把 Spring Boot 后端、MySQL、Redis、RabbitMQ 编排成容器，一条 `docker-compose up -d` 一键启动。Dockerfile 里基于 openjdk:17 镜像，复制后端 jar 包，配置启动命令。compose 里定义了四个服务，用 depends_on 保证数据库先启动，用端口映射暴露服务。"

**被问「Docker 解决什么问题」：**

> "核心是环境一致性——把应用和依赖打包成镜像，在任何装了 Docker 的机器上都能跑，不会出现'我电脑能跑，你电脑不行'的问题。另外容器化部署快、资源占用小。"

---

## 7. 诚实建议

你的实际情况是：**写了 Docker 配置，了解概念，但本地 Windows 没装 Docker，没在本地完整跑过。**

面试时如实说：

> "我写过 Dockerfile 和 docker-compose，了解镜像、容器、端口映射这些概念。本地 Windows 没装 Docker，配置是在 Linux 服务器上跑的。"

**这样答是真实的，面试官不会觉得你有问题**——因为 Docker 的核心是「懂概念 + 会写配置」，具体在哪个机器上跑不重要。
