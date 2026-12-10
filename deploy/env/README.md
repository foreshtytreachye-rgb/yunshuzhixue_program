# 运行环境变量说明（deploy/env）

本目录存放 `deploy/docker-compose.yml` 所用的环境变量模板。Compose 中的默认值仅供本地开发，**生产环境必须全部覆盖**。

## 变量清单

| 变量 | 默认值（开发） | 说明 |
|---|---|---|
| `MYSQL_ROOT_PASSWORD` | `yszx_root_dev` | MySQL root 口令 |
| `MYSQL_DATABASE` | `yszx` | 业务库名（与数据库设计一致，utf8mb4_0900_ai_ci） |
| `MYSQL_USER` / `MYSQL_PASSWORD` | `yszx` / `yszx_pass_dev` | 后端连接用的业务账号 |
| `MYSQL_PORT` | `3306` | 宿主机映射端口 |
| `REDIS_PASSWORD` | `yszx_redis_dev` | Redis 访问口令（AOF 已开启） |
| `REDIS_PORT` | `6379` | 宿主机映射端口 |
| `MINIO_ROOT_USER` / `MINIO_ROOT_PASSWORD` | `yszxminio` / `yszx_minio_dev` | MinIO 管理账号（控制台同账号登录） |
| `MINIO_BUCKET` | `yszx` | 对象存储桶名；`minio-init` 创建并开放匿名只读，`/files/yszx/...` 直链依赖此名 |
| `MINIO_API_PORT` / `MINIO_CONSOLE_PORT` | `9000` / `9001` | S3 API / 控制台端口 |
| `AI_BASE_URL` / `AI_MODEL` / `AI_API_KEY` | 空 | 后端 AI 能力层使用；Compose 服务不消费，仅作模板占位 |

## 使用方式

```bash
# 方式一：直接使用 Compose 内置的开发默认值
cd deploy && docker compose up -d

# 方式二：使用自定义变量
cp deploy/env/.env.example deploy/env/.env   # 修改后
cd deploy && docker compose --env-file env/.env up -d
```

> `.env` 含口令，不得提交到版本库。

## 服务地址（开发默认）

| 服务 | 地址 | 账号 |
|---|---|---|
| MySQL | `127.0.0.1:13306`（本机 3306 被原生 MySQL 占用，`deploy/.env` 已改为 13306；无冲突机器可改回 3306） | `yszx` / `yszx_pass_dev`（库 `yszx`） |
| Redis | `127.0.0.1:6379` | 口令 `yszx_redis_dev` |
| MinIO API | `http://127.0.0.1:9000` | `yszxminio` / `yszx_minio_dev` |
| MinIO 控制台 | `http://127.0.0.1:9001` | 同上 |

## 时区约定

- MySQL 以 `--default-time-zone=+00:00` 启动，**统一 UTC 存储**；展示层由后端转 `Asia/Shanghai`（`database-rules` 3.5 / D17）。
- Redis 每日配额等日界逻辑由应用按 `Asia/Shanghai` 构造键与 TTL，Server 时区不参与该计算。

## 数据持久化与重置

- 数据卷：`yszx-mysql-data`、`yszx-redis-data`、`yszx-minio-data`；容器重建不丢数据。
- 彻底重置开发数据：

```bash
cd deploy
docker compose down -v
```

## 国内网络说明

当前环境访问 Docker Hub 不稳定，镜像经 `docker.m.daocloud.io` 拉取后重打为标准标签。若他机网络正常，可直接 `docker compose pull` 拉取官方名称镜像。
