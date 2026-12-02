# 个人学习工作台

以学习与个人成长为核心的前后端分离工作台，不含任何职场 / 公司业务功能。

- 前端：Vue 3 + Vite 5 + TypeScript（端口 5173）
- 后端：Spring Boot 3.3 + MyBatis-Plus 3.5（端口 8080，context-path `/api`）
- 数据库：MySQL 8.0（库名 `demo`）
- 登录：账号密码注册/登录，新注册账号需管理员审核通过后才能登录；BCrypt 加密存储，Bearer Token 保持登录态
- 设计参考：[个人学习工作台-产品调研与设计参考](docs/个人学习工作台-产品调研与设计参考.md)
- 接口文档：[docs/接口说明.md](docs/接口说明.md)；运行/测试：[docs/运行文档.md](docs/运行文档.md)
- 部署：`deploy/nginx/` 提供生产（静态托管 + `/api` 反代 + HTTPS）与本地验证（反代 5173/8080）两套 Nginx 配置，见[运行文档第 11 节](docs/运行文档.md)
- 交付前审计：[docs/交付前审计.md](docs/交付前审计.md)

## 功能模块

| 模块 | 内容 |
| --- | --- |
| 总览看板 | 今日计划、逾期任务、本周目标、进行中、今日习惯、最近复盘、核心指标 |
| 学习计划 | 考试 / 技能 / 阅读 / 写作 / 语言 / 证书 / 练习项目，目标日期、每周投入、进度 |
| 个人计划（非职场） | 习惯、兴趣、创作、生活、挑战；底部含**习惯打卡与坚持率** |
| 任务清单 | 今日 / 本周 / 收集箱 / 全部 / 看板五种视图 |
| 资料库 | 课程链接、笔记、文件、书单、灵感、错题/难点 |
| 复盘 | 日 / 周 / 月，自动摘要 + 固定问题 + 心情/精力 |
| 指标 | 今日/本周学习、承诺完成率、习惯坚持率、计划执行率、估时偏差等 |
| 学习成果 | 进行中的技能、近 6 个月趋势、本月习惯、按「月份 → 学科」归档的已完成任务 |
| 学习广场 | 发帖分享学习过程与图片，支持关联计划、点赞、收藏、评论；管理员可下架 |
| 个人资料 | 账号信息、累计学习时长、完成任务数、连续学习天数、我的收藏、修改密码 |
| 后台管理 | 用户列表、重置密码、启用/停用账号、广场帖子下架、管理员操作审计（仅管理员） |

前端使用 vue-router history 真路由：九个学习模块、个人资料、后台管理与公开分享页各有独立路径（如 `/plaza`、`/profile`、`/admin`、`/share/<token>`），刷新不丢当前页，浏览器前进后退可用；未登录访问受保护页面会跳转 `/login?redirect=<原路径>`，非管理员访问 `/admin` 直接回工作台，公开分享页无需登录。

## 任务字段（按调研结论拆分）

| 字段 | 说明 |
| --- | --- |
| `name` / `type` / `subject` | 名称、类型（STUDY/PERSONAL/HABIT/MATERIAL）、学科领域 |
| `plannedDate` | **计划哪天做**；为空即进入「收集箱」 |
| `dueDate` | **最晚截止日期**，可选；过期未完成即视为延期 |
| `estimatedMinutes` | 预计时长（默认 25 分钟） |
| `actualMinutes` | **实际时长**，完成时补录，指标只认真实值 |
| `status` | `TODO / DOING / DONE / CANCELLED`，取消不删除 |
| `priority` / `isFocus` / `energy` | 优先级、今日重点、能量需求 |
| `postponedCount` | 顺延次数，用于周复盘看计划偏差 |

- **今日视图**：只显示 `plannedDate = 今天` 且未完成/未取消的任务，并显示今日容量（默认 4 小时）。
- **本周视图**：按周一至周日分组，显示每天任务量与预计时长。
- **逾期不自动顺延**：可在今日页展开逾期列表，选择「顺延今天 / 重新安排 / 放弃」。
- **看板**：待办 / 进行中 / 延期 / 已完成 / 已取消，取消单独成列。

## 习惯

- 频率支持：每天、指定星期几、每周 N 次、每 N 天。
- 打卡类型：二值（做/没做）、数量（页/个）、时长（分钟）。
- **坚持率 = 完成次数 / 应完成次数**，`SKIPPED`（跳过）不计入分母，不做断签清零。

## 指标口径

| 指标 | 口径 |
| --- | --- |
| 今日 / 本周学习 | **学习类任务**（`type=STUDY`，空值按 STUDY）已完成任务的 `actualMinutes`，按 `completedAt` 归集 |
| 承诺完成率 | 本周一至今天已到期且未取消的任务中已完成的比例；未到期不进分母 |
| 计划执行率 | 计划日期在本周且未取消的任务完成比例 |
| 时长完成率 | 本周计划任务的实际时长 / 计划时长 |
| 估时偏差 | 本周**已完成**任务的实际时长 / 预计时长（大于 1 表示低估） |
| 习惯坚持率 | 本周完成次数 / 应完成次数，跳过不计入分母 |

> 说明：时长完成率按「本周计划任务」统计，估时偏差按「本周已完成任务」统计，两者人群不同；学习时长只统计学习类任务，个人计划与资料整理任务不计入学习时长。

## 目录结构

```
网站/
├─ backend/
│  ├─ pom.xml
│  └─ src/main/
│     ├─ java/com/example/demo/
│     │  ├─ auth/        鉴权 Filter（登录态与管理员校验）
│     │  ├─ common/      Result、全局异常处理、UserContext、密码策略、限流异常、校验工具
│     │  ├─ config/      鉴权 Filter 注册、结构升级、初始管理员、Token 清理
│     │  ├─ controller/  auth/profile/achievements/shares/public-shares/posts/admin/plan/task/habit/resource/review/dashboard/metrics
│     │  ├─ dto/         AuthResponse、ProfileDto、AchievementsDto、ShareLinkDto、PublicShareDto、PostDto 等
│     │  ├─ entity/      AppUser、AuthToken、AdminAuditLog、ShareLink、Post/PostImage/PostLike/PostFavorite/PostComment、Plan、Task、Habit、HabitLog、Resource、Review
│     │  ├─ mapper/      MyBatis-Plus Mapper
│     │  └─ service/     登录、限流、后台管理、个人资料、学习成果、分享、广场、指标、看板、习惯、复盘
│     └─ resources/
│        ├─ application.yml      ← 本地开发默认配置（数据库账号密码、上传目录等）
│        ├─ application-prod.yml ← 生产配置：数据库变量占位，无默认值
│        ├─ META-INF/spring.factories ← 注册生产环境启动前校验
│        └─ db/init.sql          ← 建库建表 + 示例数据 + 增量索引
├─ frontend/
│  ├─ vite.config.ts        ← /api 开发代理、CSP 响应头
│  └─ src/
│     ├─ router.ts          vue-router 路由表与登录/管理员守卫
│     ├─ App.vue            工作台外壳，按路由 meta 区分登录页、公开分享页与工作台
│     ├─ views/             登录、九个学习模块、个人资料、公开分享、后台管理
│     ├─ components/        PageHeader、StatePanel、AppModal、UserAvatar、AuthImage、TaskLine、HabitPanel
│     ├─ api/               fetch 封装、Token 存储、类型
│     └─ utils/             labels.ts 文案/选项、shareCard.ts 分享卡绘制与二维码
├─ deploy/nginx/            Nginx 生产/本地验证配置、自签证书脚本
└─ docs/                    产品调研、接口说明、运行文档、多 Agent 汇总、交付前审计
```

## 一、配置数据库

### 1. 修改账号密码

`backend/src/main/resources/application.yml` 的 `spring.datasource` 段：

- `username` 默认 `root`，`password` 默认为空，请用环境变量 `DB_PASSWORD` 填入本机 MySQL 密码
- 也可以用环境变量覆盖其余配置（优先级更高）：`DB_USER` / `DB_PASSWORD` / `DB_HOST` / `DB_PORT` / `DB_NAME`
- JDBC URL 已带 `createDatabaseIfNotExist=true`，首次启动会自动建库

### 2. 执行初始化 SQL

方式一（推荐，手动执行一次）：

```powershell
mysql -u root -p < "d:\Agent\Trea\网站\backend\src\main\resources\db\init.sql"
```

方式二（由应用执行一次，不需要在命令行输入密码）：

```powershell
$env:SQL_INIT_MODE="always"
mvn spring-boot:run
# 首次启动会自动执行 db/init.sql；确认数据已建好后，去掉该环境变量正常启动即可
```

脚本可重复执行，会创建 `demo` 库和以下 15 张表，并写入示例数据：

- 账号与权限：`app_user`、`auth_token`、`admin_audit_log`
- 学习成果分享：`share_link`
- 学习广场：`post`、`post_image`、`post_like`、`post_favorite`、`post_comment`
- 业务数据：`plan`、`task`、`habit`、`habit_log`、`resource`、`review`

## 二、启动后端

```powershell
cd "d:\Agent\Trea\网站\backend"
mvn spring-boot:run
```

`mvn` 不在 PATH 时：

```powershell
& "D:\Tool\Maven\apache-maven-3.9.16\bin\mvn.cmd" -f "d:\Agent\Trea\网站\backend\pom.xml" spring-boot:run
```

打包运行：

```powershell
& "D:\Tool\Maven\apache-maven-3.9.16\bin\mvn.cmd" -f "d:\Agent\Trea\网站\backend\pom.xml" -DskipTests package
$env:DB_PASSWORD="你的密码"
java -jar "d:\Agent\Trea\网站\backend\target\demo-backend-0.0.1-SNAPSHOT.jar"
```

### 生产环境配置（prod）

本地开发直接使用 `application.yml` 的默认值，不受生产配置影响。生产环境通过 `application-prod.yml` 启动，数据库连接**只从环境变量读取，没有任何默认值**：

```powershell
$env:SPRING_PROFILES_ACTIVE = "prod"
$env:DB_HOST = "127.0.0.1"
$env:DB_PORT = "3306"
$env:DB_NAME = "demo"
$env:DB_USER = "app_user"
$env:DB_PASSWORD = "你的强密码"
java -jar "d:\Agent\Trea\网站\backend\target\demo-backend-0.0.1-SNAPSHOT.jar"
```

也可以显式传 profile：`java -jar demo-backend-0.0.1-SNAPSHOT.jar --spring.profiles.active=prod`。

| 必需变量 | 说明 | 示例 |
| --- | --- | --- |
| `DB_HOST` | 数据库主机 | `127.0.0.1` |
| `DB_PORT` | 数据库端口 | `3306` |
| `DB_NAME` | 库名（需已存在） | `demo` |
| `DB_USER` | 数据库账号 | `app_user` |
| `DB_PASSWORD` | 数据库密码 | `********` |

- 缺少任意一个变量时应用会在启动前失败，并列出全部缺失项，例如：`生产环境（prod）缺少必需的环境变量：DB_HOST, DB_PORT...`。
- 生产 URL 不带 `createDatabaseIfNotExist=true`，请先用 `db/init.sql` 或 DBA 建好库表。
- 首次启动前可另外设置 `APP_BOOTSTRAP_ADMIN_USERNAME` / `APP_BOOTSTRAP_ADMIN_PASSWORD` 创建初始管理员；上传目录建议用 `APP_UPLOAD_DIR` 指定绝对路径。
- 启动配置守卫：未启用 `prod` 时启动日志会输出 ERROR 强提示当前数据源；显式设置 `APP_ENV=production` 但未启用 `prod` 会直接启动失败，避免误连本地默认库。
- 完整说明与排错见 [docs/运行文档.md](docs/运行文档.md#41-生产环境配置prod)。

## 三、启动前端

```powershell
cd "d:\Agent\Trea\网站\frontend"
npm install
npm run dev
```

打开 `http://localhost:5173`。开发代理配置在 `frontend/vite.config.ts`：`/api` → `http://localhost:8080`，后端 context-path 也是 `/api`，因此不需要 rewrite。构建命令为 `npm run build`（先 `vue-tsc --noEmit` 做类型检查）。开发服务器固定监听 `127.0.0.1`，便于 Nginx 反向代理。

### 生产部署（Nginx）

- 生产配置 `deploy/nginx/nginx.prod.conf`：443 托管 `frontend/dist`，`/api` 反代到 8080，`try_files $uri $uri/ /index.html` 支持刷新子路由，含 gzip、静态资源缓存与 `limit_req` 按 IP 限流。
- 本地验证配置 `deploy/nginx/nginx.dev.conf`：`/` 反代到 5173（含 Vite HMR WebSocket），`/api` 反代到 8080。
- 自签证书：`deploy/nginx/generate-self-signed-cert.ps1` 生成到 `deploy/nginx/certs/`，用于本机跑通 443。
- 完整操作、换正式证书步骤与 Windows 中文路径注意事项见 [docs/运行文档.md](docs/运行文档.md) 第 11 节。

## 四、登录、多用户与权限

- 打开前端先看到登录 / 注册页；未登录或 Token 失效时，请求返回 HTTP 401，前端清掉本地 Token 并回到登录页。
- 用户名规则：3-32 位字母、数字或下划线；昵称可选，最长 50 字符。
- 密码使用 BCrypt 哈希存储；登录签发随机 Token，数据库只保存 SHA-256 摘要，默认 7 天有效；退出登录会作废该账号全部 Token（含其他设备）。
- **注册审核**：新注册账号默认为待审核状态，注册成功不会直接登录；注册时可填写「申请说明」（≤200 字，说明想用工作台做什么），管理员在后台「注册审批」中可查看说明并直接通过或拒绝（拒绝理由选填）。已有账号和引导管理员默认已通过，不会被锁在外面。
- **密码强度**：8-64 位，且必须同时包含字母和数字；注册、修改密码、管理员重置密码、初始管理员创建统一使用该规则。
- 计划、任务、习惯、复盘、资料全部按 `user_id` 隔离，越权读写返回「不存在」。
- **升级旧库**：启动时自动建 `app_user / auth_token` 及新增表，并给旧业务表补 `user_id` 列；升级后第一个注册的账号会接管升级前 `user_id` 为 NULL 的历史数据（仅数据归属，不授予管理员）。

### 初始管理员

- **注册接口不会授予管理员**，不存在“首个注册者自动成为管理员”的先到先得问题。
- 系统没有任何管理员时，启动阶段会读取环境变量创建（或把同名账号提升为）管理员：

  ```powershell
  $env:APP_BOOTSTRAP_ADMIN_USERNAME="root"
  $env:APP_BOOTSTRAP_ADMIN_PASSWORD="root12345"
  mvn spring-boot:run
  ```

  未配置时只在日志中告警，不会自动提升任何注册账号。已有管理员时该步骤直接跳过。
- 提升已存在账号时只修改 `is_admin` 与停用标记，不会重置该账号密码。

### 后台管理

- 管理员登录后，侧边栏出现「后台管理」（地址 `/admin`）；非管理员看不到入口，手输 `/admin` 会被前端路由守卫直接回退到 `/`，后端 `/api/admin/**` 由 `AuthFilter` 统一返回 403。
- 鉴权在 Servlet Filter 中完成，**未登录访问 `/admin` 返回 401、非管理员返回 403**；即使是方法不匹配或不存在的 `/admin` 路径，也会先经过 401/403 判定，不会绕过到 404 / 405。
- 支持：**注册审批**、用户列表、重置任意账号密码、修改自己的密码、启用 / 停用账号、查看管理员操作审计日志、查看并下架广场帖子。
- **注册审批**：审批列表展示用户填写的申请说明；待审核账号登录时会提示「账号正在审核中」，通过后可正常登录。拒绝理由选填：填写的原因会展示给对方，不填也能直接拒绝；两种情形都会记录状态与审计日志。只允许审核待审核账号，已有账号不会被误操作锁在门外。
- **停用策略**：停用只打标记，不删除任何业务数据；停用后不能登录，已签发 Token 立即失效，可随时重新启用。为保证系统始终有管理员，禁止停用自己和最后一个管理员。
- 修改自己的密码需要校验当前密码，成功后该账号全部 Token 作废，需要重新登录。
- **审计日志**：注册审批（通过 / 拒绝）、重置密码、启用、停用、下架广场帖子会写入 `admin_audit_log`，管理页可查看最近 50 条，接口为 `GET /api/admin/audit-logs?limit=50`（`limit` 会被限制在 1-200）。
- 下架广场帖子只把 `status` 改为 `REMOVED`，帖子、图片、评论与互动数据保留，广场不再展示。

## 五、学习广场

- 所有广场接口都需要登录；帖子可带最多 9 张图片，单张不超过 5MB，仅支持 jpg / png / webp。
- 发帖内容必填、最多 2000 字；可选关联自己的学习计划，关联时需选择「进行中 / 已完成」。
- Feed 支持「最新 / 热门」排序：热门按 `赞×3 + 收藏×2 + 评论×4` 在 SQL 中排序；结果分页返回，`page` 从 1 开始、`size` 缺省 10、上限 50，前端通过「加载更多」追加。
- 帖子详情与评论均分页：详情默认返回第 1 页评论（每页 20 条），可调用 `GET /api/posts/{id}/comments` 继续加载评论。
- 点赞、收藏为切换语义，返回最新状态与计数；评论最多 500 字。
- 帖子作者可删除自己的帖子（连同图片、评论、点赞、收藏）；评论作者可删除自己的评论，帖子作者也可删除自己帖子下的评论。
- 图片保存在本地磁盘（默认 `./data/uploads`，从 `backend` 目录启动时即 `backend/data/uploads`，可用 `APP_UPLOAD_DIR` 修改），数据库只存文件名与元信息；图片通过需要登录的 `/api/posts/images/{fileName}` 读取，前端用带 Token 的 `fetch` 转 Blob 展示。
- 管理员可通过后台或 `PUT /api/admin/posts/{id}/take-down` 下架帖子。

## 六、学习成果与分享

- 「学习成果」页展示：累计完成任务、累计学习时长、连续学习天数、本月完成；进行中的学习计划；近 6 个月学习时长趋势；本月习惯坚持情况；按月份与学科归档的已完成任务。
- 分享卡有三种类型，创建时生成快照，后续数据变化不影响已生成的分享：
  - `SKILL`：传入 `planId`，仅支持自己的、`STUDY` 且 `ACTIVE` 的计划，展示已学时长与第几天。
  - `RECORD`：传入 `taskId`，仅支持自己的、已完成的记录，展示完成日期与本次实际时长。
  - `MONTH`：传入 `month`（`yyyy-MM`），该月至少有一条已完成记录，展示月度时长与完成数。
- 分享链接使用 24 字节随机 Token（Base64URL），公开只读：
  - 分享卡为 900×1200 PNG，包含二维码，二维码指向 `/share/<token>`。
  - 公开页无需登录，只返回这一条分享快照；用户可随时「关闭分享」，关闭后公开接口立即返回「分享已关闭或不存在」。
- 分享记录在「学习成果」页的「我的分享」中查看、复制链接或关闭。

## 七、个人资料

- 侧边栏底部进入「个人资料」，展示昵称、用户名、角色、注册时间、累计学习时长、完成任务数、连续学习天数。
- 累计学习时长只统计学习类任务的实际时长；完成任务数统计所有已完成任务；连续学习天数按有学习记录的自然日向前连续计算（今天尚未学习时从昨天开始数）。
- 「我的收藏」汇总学习广场中收藏的帖子，可直接取消收藏。
- 「修改密码」需要验证当前密码，成功后所有设备需要重新登录。

## 八、安全加固

- **登录限流**：同一 IP 5 分钟内最多 10 次登录尝试；同一用户名连续失败 5 次锁定 15 分钟。
- **注册限流**：同一 IP 1 小时内最多 5 次注册尝试。触发限流统一返回 HTTP 429。
- **真实客户端 IP**：后端仅信任 `app.trusted-proxies`（默认本机回环）传来的 `X-Forwarded-For` / `X-Real-IP`；Nginx 覆盖写入 `X-Forwarded-For $remote_addr`，避免客户端伪造 IP 绕过限流。代理不在本机时通过 `APP_TRUSTED_PROXIES` 配置其地址。
- **Nginx 限流**：生产 Nginx 另按真实客户端 IP 限流（普通接口 10 r/s、突发 20；`/api/auth/` 路径 2 r/s、突发 5，含登录、注册、me、退出、改密）。
- **防账号枚举**：用户名重复时返回统一的「注册失败，请更换用户名或稍后重试」，且先执行 BCrypt 再查重以减小响应时间差异。
- **异常处理**：请求体为 JSON `null` 统一返回 400「请求体不能为空」；鉴权 Filter 内数据库异常也返回统一 `Result` 结构；点赞/收藏/复盘保存的并发唯一键冲突按幂等成功或更新处理，不再返回 500。未知路径 404、方法不支持 405、参数/业务错误 400、未登录 401、无权限 403、限流 429、未预期异常 500；500 只返回通用文案，不回显原始异常或数据库信息。
- **数据隔离**：所有业务查询都带当前 `user_id`；计划、任务、习惯、资料、复盘、分享、广场内容的越权访问按「不存在」或「只能操作自己的」处理。
- **资料链接**：只允许 `http` / `https`，拒绝 `javascript:`、`data:` 等协议。
- **图片上传**：按文件头（magic bytes）识别真实类型，仅接受 jpg/png/webp，单张 5MB、每帖最多 9 张；文件名为随机 UUID；读取时校验文件名并限制在上传目录内，防止路径穿越。
- **CSP**：`index.html` 的 meta、Vite 开发/预览响应头与 Nginx 生产响应头都设置了 Content-Security-Policy；`script-src 'self'`（不允许内联脚本），`style-src` 保留 `'unsafe-inline'` 以支持 Vue 动态样式；`frame-ancestors` 仅通过响应头生效（Nginx 已设置 `'none'`）。
- **过期 Token 清理**：定时任务默认每小时删除 `auth_token` 中已过期的记录，可用 `TOKEN_CLEANUP_INTERVAL_MS` 调整。
- **传输与存储**：密码只存 BCrypt 哈希，Token 只存 SHA-256 摘要；公开分享 Token 为随机值，不包含用户信息。

## 九、接口一览

统一响应：`{ "code": 0, "message": "ok", "data": ... }`，`code=0` 为成功，非 0 为业务错误码（如参数错误 `10002`、未登录 `11000`、资源不存在 `20000`）；HTTP 状态码保留 400/401/403/404/405/413/415/429/500 的传输语义，不再与 `code` 相等。除图片接口 `/api/posts/images/{fileName}` 成功时返回二进制外，其他 JSON 接口（含容器级 `/error`）均使用该结构；日期时间统一为秒级 `yyyy-MM-ddTHH:mm:ss`。完整错误码见 [docs/接口说明.md](docs/接口说明.md) 1.2.1。

除注册、登录、公开分享页与错误页外，所有接口都需要请求头 `Authorization: Bearer <token>`。

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/api/auth/register` | 提交注册申请，账号待审核（不返回 token） |
| POST | `/api/auth/login` | 登录，返回 token 与账号信息 |
| GET | `/api/auth/me` | 用当前 token 获取账号（前端刷新时校验登录态） |
| POST | `/api/auth/logout` | 退出登录并作废该账号全部 Token |
| PUT | `/api/auth/password` | 修改自己的密码（校验旧密码） |
| GET | `/api/profile` | 个人资料与累计学习数据 |
| GET | `/api/achievements` | 学习成果聚合 |
| GET/POST | `/api/shares` | 我的分享列表 / 创建分享 |
| PUT | `/api/shares/{id}/close` | 关闭自己的分享 |
| GET | `/api/public/shares/{token}` | 公开只读分享快照（无需登录） |
| GET | `/api/posts?sort=latest\|hot&page=1&size=10` | 学习广场 Feed（分页，`size` 上限 50） |
| GET | `/api/posts/favorites` | 我的收藏 |
| GET | `/api/posts/{id}?commentPage=1&commentSize=20` | 帖子详情与首页评论 |
| GET | `/api/posts/{id}/comments?page=1&size=20` | 评论分页（加载更多） |
| POST | `/api/posts` | 发帖（multipart：content / planId / studyStatus / images） |
| DELETE | `/api/posts/{id}` | 删除自己的帖子 |
| POST | `/api/posts/{id}/like` | 点赞 / 取消点赞 |
| POST | `/api/posts/{id}/favorite` | 收藏 / 取消收藏 |
| POST | `/api/posts/{id}/comments` | 发表评论 |
| DELETE | `/api/posts/{postId}/comments/{commentId}` | 删除评论 |
| GET | `/api/posts/images/{fileName}` | 读取帖子图片（需登录） |
| GET | `/api/admin/users?page=1&size=10` | 用户列表（分页，仅管理员） |
| GET | `/api/admin/users/pending?page=1&size=10` | 待审核注册申请（分页，仅管理员） |
| PUT | `/api/admin/users/{id}/review` | 通过 / 拒绝注册申请（仅管理员） |
| PUT | `/api/admin/users/{id}/password` | 重置指定账号密码（仅管理员） |
| PUT | `/api/admin/users/{id}/status` | 启用 / 停用账号（仅管理员） |
| GET | `/api/admin/audit-logs?limit=50` | 管理员操作审计日志（仅管理员） |
| GET | `/api/admin/posts?page=1&size=10` | 广场帖子列表（分页，仅管理员） |
| PUT | `/api/admin/posts/{id}/take-down` | 下架帖子（仅管理员） |
| GET | `/api/dashboard` | 总览看板 |
| GET | `/api/metrics` | 指标统计 |
| GET/POST | `/api/plans` | 计划列表（`?kind=STUDY/PERSONAL`）/ 新建 |
| PUT/DELETE | `/api/plans/{id}` | 更新 / 删除计划 |
| GET | `/api/tasks?view=today\|week\|inbox\|overdue\|all` | 任务视图 |
| POST | `/api/tasks` | 新建任务 |
| PUT/DELETE | `/api/tasks/{id}` | 更新 / 删除任务 |
| POST | `/api/tasks/{id}/postpone?to=yyyy-MM-dd` | 顺延并累计次数 |
| GET/POST | `/api/habits` | 习惯列表（含今日状态与本周坚持率）/ 新建 |
| PUT/DELETE | `/api/habits/{id}` | 更新 / 归档 |
| POST | `/api/habits/{id}/logs` | 打卡（`DONE` / `SKIPPED`），同日覆盖 |
| DELETE | `/api/habits/{id}/logs?date=yyyy-MM-dd` | 撤销当日打卡 |
| GET/POST | `/api/resources` | 资料列表 / 新建 |
| GET/POST | `/api/reviews` | 复盘列表 / 保存（同类型同周期覆盖） |
| GET | `/api/reviews/summary?type=DAY&date=...` | 复盘自动摘要 |
| PUT/DELETE | `/api/reviews/{id}` | 更新 / 删除复盘 |

字段、校验规则与错误码详见 [docs/接口说明.md](docs/接口说明.md)。

## 十、其他说明

- 输入明显像职场内容（会议、汇报、KPI、客户等）时，保存前会弹窗提醒：「这看起来像职场工作，建议改写为个人学习/成长任务」，可选择继续保存或返回修改。
- 数据库连不上时后端仍可启动，只有访问数据的页面会返回统一错误 JSON；登录与限流同样依赖数据库，数据库不可用时登录会失败。
- `npm install` 网络超时可改用镜像：`npm install --registry=https://registry.npmmirror.com`。
- 8080 / 5173 被占用时，分别修改 `application.yml` 的 `server.port` 与 `vite.config.ts` 的 `server.port` / proxy target。
- 已知限制（详见交付前审计）：限流器为进程内存储、重启清零且不跨实例共享，经 Nginx 后后端按 IP 的计数会共享代理 IP；个人资料、成果以及复盘摘要仍为内存聚合，数据量大时有性能压力；图片仍保存在本地磁盘。
