# 云枢智学

AI 赋能的智能面试训练平台：刷题 → 错题 → AI 模拟面试 → 报告补强。

## 技术栈

| 层 | 选型 |
|---|---|
| 后端 | Java 17 · Spring Boot 3.3 · Spring Security + JWT · MyBatis-Plus · MySQL 8 · Redis 7 · MinIO · springdoc-openapi |
| 前端 | Vue 3.4 · TypeScript 5 · Vite 5 · Pinia · Vue Router · Element Plus · ECharts · pnpm |
| 部署 | 宿主机 Nginx 同域分区 + Docker Compose（MySQL / Redis / MinIO） |

设计依据：`docs/design/01~05`；接口与数据契约：`docs/design/03.数据库设计.md`、`docs/design/04.API接口设计.md`。

## 目录

```
backend/        后端服务（Spring Boot 单体，按领域分包）
portal-web/     学员端（部署在 /）
admin-web/      管理端（部署在 /admin/，构建 base=/admin/）
deploy/         Compose、Nginx 配置、构建/部署脚本
scripts/sql/    数据库建表脚本（schema.sql，唯一来源）
docs/           需求、设计与规范
prototype/      页面原型（只读参考）
```

## 本地启动

### 1. 基础设施

```bash
cd deploy
docker compose up -d          # MySQL(13306) / Redis(6379) / MinIO(9000,9001)
docker compose ps             # 三个服务 healthy；minio-init 一次性退出 0
```

> 本机 3306 被原生 MySQL 占用，容器映射到 **13306**，见 `deploy/.env`。

### 2. 后端

```bash
cd backend
mvn spring-boot:run                    # dev profile，需先启动基础设施
# 或 java -jar target/yunshu-zhixue-backend-0.1.0-SNAPSHOT.jar
```

- 服务：<http://127.0.0.1:8080>
- OpenAPI：`/v3/api-docs/portal`、`/v3/api-docs/admin`；Swagger UI：`/swagger-ui.html`
- 默认连库：`jdbc:mysql://127.0.0.1:13306/yszx`（账号见 `deploy/env/README.md`）

### 3. 前端

```bash
cd portal-web && pnpm install && pnpm dev    # http://127.0.0.1:5173/
cd admin-web  && pnpm install && pnpm dev    # http://127.0.0.1:5174/admin/
```

开发态 Vite 代理：`/api` → `8080`，`/files` → MinIO `9000`。

### 4. 构建与部署

```bash
deploy/scripts/build.sh        # 产物：deploy/dist/{backend/app.jar,portal,admin}
deploy/scripts/deploy.sh       # 需要 DEPLOY_HOST；见脚本头部说明
```

## 工程约定

- 接口前缀：学员端 `/api/portal/v1/**`、管理端 `/api/admin/v1/**`；统一响应 `{ code, message, data, fieldErrors, fileErrors }`。
- 双端 token 域独立（`aud: portal|admin`），权限由服务端按请求装载；管理端权限点用 `@RequirePermission`、前端用 `v-permission`。
- 前端类型由 `openapi.json` 生成：后端启动后执行 `pnpm gen:types`（输出到 `src/types/generated/`，禁止手改）。
- 数据库不建物理外键；全站逻辑删除（例外表见 03 §6）；时间统一 UTC 存储、接口按 Asia/Shanghai 展示。
- `deploy/env/.env` 含口令，不得提交版本库；生产密钥全部走环境变量。

## 当前进度

- 基础工程已就绪（构建、配置、安全骨架、统一响应、异常处理、前端路由/请求/权限骨架）。
- **管理端认证闭环已完成**：登录、令牌刷新、登出（访问令牌黑名单）、当前管理员信息、内置管理员密码初始化、按请求装载角色与叶子权限。
  - 开发默认账号：`admin` / `yszx@123456`
  - 密码来源于 `app.default-password`（环境变量 `APP_DEFAULT_PASSWORD`，**生产必须显式设置**），仅在内置管理员仍为占位哈希时初始化。
- 管理端页面基本布局已完成（11 个页面，业务数据按模块逐步接入）。
- **内容管理 · 学科管理已完成**：
  - 学科统计卡（总学科数 / 有阶段的学科 / 阶段总数 / 题目总数）与学科卡片（课程数 / 路线数 / 题目数）。
  - 学科新增、编辑、删除、上移 / 下移，主题色与 Emoji 图标维护；删除按关联阶段/题目/课程/路线拦截（30007）。
  - 学科下阶段新增、编辑、删除、上移 / 下移、启用 / 停用；管理端展示全部未删除阶段并支持重新启用。
  - 已按课程内容为 10 个学科补齐 **80 个主题阶段**（图标统一 📁；学科 1 下原有两条测试阶段已删除）。
- **内容管理 · B站课程库已完成**：
  - 统计卡（课程总数 / 总时长 / 关联学科数）与分页列表，支持课程标题/BV 号搜索、学科宽口径筛选、来源筛选。
  - 课程新增、编辑、删除；所属学科有序多选（第一个为主学科，「其他学科」为兜底单选），BV 号全库唯一（含已删除占位）。
  - Excel 两段式批量导入（预览 → 确认，预览令牌存 Redis 30 分钟）、导入模板下载；表头按列名识别，多学科一格按中英文逗号拆分，未知学科记警告并归入「其他学科」，任一行无效整份拒绝。
  - 已导入 `B站-课程数据文件.xlsx` 的 437 门课程（含新建学科「其他学科（原前端-鸿蒙-安卓-大数据等）」承载 143 门）。
- **内容管理 · 题库管理已完成（A-Q01~A-Q15）**：
  - 统计卡 7 项（总数 / 已上架 / 待审核 / 单选 / 多选 / 判断 / 简答），附带按学科分组的阶段字典；列表筛选（关键词、阶段、题型、难度、状态）、分页、批量上下架 / 批量删除。
  - 题目新增 / 编辑 / 删除、审核通过 / 不通过（必填驳回原因）、上下架、重新提交；详情含选项、判断 / 简答答案、解析、标签与答题统计。
  - Excel 两段式导入（按表头名识别、四类题型混排、选项列可选、任一行无效整份拒绝）、导入模板下载、按当前筛选导出（14 列、可回灌）。
  - 已导入 3 份测试数据共 **313 道题目**（单选 77 / 多选 38 / 简答 198），按设计初始状态均为「待审核」。
- **内容管理 · 学习路线管理已完成（管理端 A-R01~A-R12）**：
  - 卡片列表（全量返回、不分页不筛选）：路线名/状态/学科/适合学历/课程数/总时长/描述/前 4 门课程预览；预览、编辑、课程管理、删除、启用/禁用。
  - 新建/编辑弹窗：「基本信息 + 路线课程」两段式，课程按所选学科勾选并支持排序；新建按 A-R02 → A-R07 → A-R09 串联提交，编辑按 A-R07/A-R08/A-R09 差量同步。
  - 课程管理详情页：扁平有序课程表、↑↓ 排序、移除课程；「从课程库添加」按「本学科课程 / 其他学科课程」分组、已添加置灰、支持多选。
  - 新增 **A-R12** `GET /routes/course-options?subjectId=`（权限 `route:view`），解决新建弹窗尚无路线 id 时的候选课程来源；编辑弹窗仍用 A-R11。
  - 学员端学习路线（P-R01~P-R03）按 D4-12 留待学员端阶段实现，本轮不动其契约。
- **系统管理四模块已完成**：
  - 用户管理：列表筛选、新增/编辑、单/批量启禁用与删除、重置密码、详情 + 最近操作；内置账号与当前账号保护。
  - 角色管理：角色卡片、新增/删除、9 组 33 项权限树编辑（全量覆盖 + 组节点派生），仅超级管理员可访问。
  - 操作日志：筛选、详情、CSV 导出、物理清空（保留一条留痕）；登录/登出与各写操作自动异步落库。
  - 系统设置：平台名称/描述/Logo/默认头像，图片上传至 MinIO；学员端通过 P-S01 读取并联动品牌、标题与 favicon。
- 其余业务接口与页面尚待按 `docs/design/04.API接口设计.md` 逐模块实现。
