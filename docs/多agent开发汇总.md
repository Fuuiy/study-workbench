# 多 Agent 开发汇总

日期：2026-12-01
范围：个人学习工作台（Vue 3 + Spring Boot 3.3 + MySQL 8）

## 1. 总体情况

项目大体按「基础学习工作台 → 账号体系与学习成果 → 学习广场与安全加固 → 生产部署与注册审核 → 真路由与广场完善」推进，细分轮次如下。每一轮按功能域拆分写入边界，最后统一做接口、测试与文档核对。

| 轮次 | 主题 | 主要产出 | 当前状态 |
| --- | --- | --- | --- |
| 第一轮 | 基础学习工作台 | 七个学习模块、统一页头/状态组件、校验与指标口径修复 | 历史基线，后续扩展为九个学习模块 |
| 第二轮 | 账号体系与管理后台 | 注册/登录/Token、密码策略、限流、管理员后台、审计日志、旧库结构升级 | 已完成 |
| 第三轮 | 学习成果、分享与公开页 | 个人资料页、学习成果页、分享卡、公开分享页 | 已完成 |
| 第四轮 | 学习广场 | 帖子/图片/点赞/收藏/评论、管理员下架 | 已完成 |
| 第五轮 | 安全加固与首次交付审计 | 统一异常、CSP、上传白名单、审计结论 | 已完成 |
| 第六轮 | 生产部署与 HTTPS | Nginx 生产/本地验证配置、自签证书脚本、history 回退、gzip/缓存/限流 | 已完成 |
| 第七轮 | 生产配置拆分与注册审核 | `application-prod.yml` + 启动前环境变量校验、待审核/通过/拒绝、申请说明与拒绝理由 | 已完成 |
| 第八轮 | 真路由与广场完善 | vue-router history 路由、广场 Feed/评论分页、文件头校验、孤儿文件清理、下架审计、413/415 | 已完成 |
| 第九轮 | 后台列表分页与指标 SQL 聚合 | 后台用户/待审核/帖子列表分页、前端加载更多、指标与看板统计下推 SQL | 已完成 |
| 第十轮 | 跨标签页登录态一致性 | 监听 `storage` 同步 Token 对应用户，修复「显示 A、实际以 B 身份发帖」 | 已完成 |
| 第十二轮 | 真实环境验收与并发死锁修复 | 20 并发点赞/收藏/评论、页码越界、复盘周期冲突验收；收藏插入改 `INSERT IGNORE` | 已完成 |
| 第十一轮 | 全方位黑盒测试 | 独立库与端口覆盖核心业务、权限、异常、并发、指标口径与前端展示，产出问题清单 | 已完成（未改业务代码） |
| 第十二轮 | 修复并发计数与分页/复盘 500 | 原子互动计数、分页页码上限 400、复盘周期冲突 400，并完成复测与回归 | 已完成 |
| 第十三轮 | 统一响应结构收口 | 审计全部 Controller 的信封覆盖；错误码由 HTTP 状态派生；补齐 `/error` 兜底与日期时间秒级序列化 | 已完成 |
| 第十四轮 | 细化业务错误码 | 新增 `ErrorCode` 分域错误码与 `BusinessException`，失败响应 `code` 改为业务码，HTTP 状态与前端交互保持不变 | 已完成 |

> 第一轮的「11 个测试类 / 83 个用例」是当时状态；当前测试规模为 **36 个测试类 / 212 个用例**。

## 2. 各轮明细

### 2.1 第一轮：基础学习工作台（历史基线）

- 七个学习模块：总览看板、学习计划、个人计划、任务清单、资料库、复盘、指标。
- 统一页头与加载/空/错误状态组件：[PageHeader.vue](file:///d:/Agent/Trea/网站/frontend/src/components/PageHeader.vue)、[StatePanel.vue](file:///d:/Agent/Trea/网站/frontend/src/components/StatePanel.vue)。
- 入参校验统一返回 400，下推任务过滤条件，补充 `habit.archived`、`habit_log.log_date`、`review.period_start` 等索引。
- 首批 11 个测试类覆盖 7 个 Controller 与 4 个 Service。
- 当时遗留：原生 `prompt` / `confirm` 尚未全部替换、无前端路由、无真实库集成测试、无前端测试、时间不可注入。

### 2.2 第二轮：账号体系与管理后台

**账号与登录**

- 鉴权 Filter：[AuthFilter.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/auth/AuthFilter.java)，在进入 Spring MVC 前统一处理 401/403，`/admin/**` 先校验管理员，避免方法不匹配或未知路径绕过。
- 注册/登录/退出/改密：[AuthService.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/service/AuthService.java)、[AuthController.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/controller/AuthController.java)。
  - 密码 BCrypt，Token 随机串只存 SHA-256，7 天有效。
  - 退出登录与修改密码都会作废该账号全部 Token。
  - 注册不授予管理员；重复用户名统一文案；首个账号接管旧库 `user_id IS NULL` 的历史数据。
- 密码策略统一：[PasswordPolicy.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/common/PasswordPolicy.java)，8-64 位且同时包含字母和数字。
- 登录/注册限流与失败锁定：[AuthAttemptService.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/service/AuthAttemptService.java)。
- 初始管理员：[AdminBootstrap.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/config/AdminBootstrap.java)，仅在系统没有任何管理员时按环境变量创建/提升。
- 旧库结构升级：[SchemaMigration.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/config/SchemaMigration.java)，补齐新表、`user_id` 列、审核列与索引。
- 过期 Token 清理：[TokenCleanupTask.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/config/TokenCleanupTask.java)。

**管理后台**

- 用户列表、重置密码、启停账号：[AdminService.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/service/AdminService.java)、[AdminController.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/controller/AdminController.java)。
- 禁止停用自己与最后一个管理员；停用只标记，不删除数据，并立即作废 Token。
- 审计日志：[AdminAuditController.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/controller/AdminAuditController.java)，`limit` 限制在 1-200。

**权限隔离**

- 计划、任务、习惯、资料、复盘、分享、广场内容的所有查询都带当前 `user_id`。
- 跨账号读写统一按「不存在」或「只能操作自己的」返回 400，不泄露他人资源是否存在。

### 2.3 第三轮：个人资料、学习成果与分享

- [ProfileService.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/service/ProfileService.java) 聚合账号信息、累计学习时长、完成任务数、连续学习天数；[ProfileView.vue](file:///d:/Agent/Trea/网站/frontend/src/views/ProfileView.vue) 展示资料、我的收藏、修改密码。
- 学习时长口径抽到 [LearningStats.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/service/LearningStats.java)：只统计 `type=STUDY`（空值按 STUDY）且已完成的任务。
- [AchievementsService.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/service/AchievementsService.java) 输出累计数据、进行中的学习计划、近 6 个月趋势、本月习惯与按月份/学科归档。
- [ShareService.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/service/ShareService.java) 生成 `SKILL` / `RECORD` / `MONTH` 三类快照，Token 为 24 字节随机 Base64URL；关闭后公开接口立即失效。
- [shareCard.ts](file:///d:/Agent/Trea/网站/frontend/src/utils/shareCard.ts) 绘制 900×1200 PNG 分享卡与二维码；[ShareView.vue](file:///d:/Agent/Trea/网站/frontend/src/views/ShareView.vue) 提供无需登录的 `/share/<token>` 页面。

### 2.4 第四轮：学习广场

- 帖子、图片、点赞、收藏、评论五张表与实体：[Post.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/entity/Post.java) 等。
- [PostService.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/service/PostService.java)：发帖、最新/热门 Feed、详情与评论、点赞/收藏切换、删除权限、管理员下架。
- [PostImageStorage.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/service/PostImageStorage.java)：jpg/png/webp、单张 5MB、每帖最多 9 张、UUID 文件名、目录穿越校验。
- [PlazaView.vue](file:///d:/Agent/Trea/网站/frontend/src/views/PlazaView.vue) 支持发帖、排序、点赞/收藏/评论与删除；[AuthImage.vue](file:///d:/Agent/Trea/网站/frontend/src/components/AuthImage.vue) 用带 Token 的 `fetch` 读取图片 Blob。

### 2.5 第五轮：安全加固与首次交付审计

- 登录/注册限流、失败锁定、统一 429；防账号枚举：先 BCrypt 再查重。
- 统一异常处理：400/401/403/404/405/413/415/429/500，500 不回显原始异常。
- 资料链接只允许 http/https；图片上传白名单与路径穿越防护。
- 审计结论见 [交付前审计.md](交付前审计.md)；首次审计指出的多项问题已在后续轮次修复。

### 2.6 第六轮：Nginx 反向代理与 HTTPS 部署

- 新增 [nginx.prod.conf](file:///d:/Agent/Trea/网站/deploy/nginx/nginx.prod.conf)：80 → 443 跳转，443 HTTPS + `frontend/dist` 静态托管，`/api` 反代 8080，`try_files $uri $uri/ /index.html` 支持 history 路由刷新，gzip、`/assets/` 30 天缓存、`index.html` 不缓存。
- 按 IP 限流：普通接口 10 r/s（突发 20），`/api/auth/` 路径 2 r/s（突发 5，含登录、注册、me、退出、改密），超限 429。
- 安全响应头：CSP（`script-src 'self'`、`frame-ancestors 'none'`）、`X-Frame-Options`、`X-Content-Type-Options`、`Referrer-Policy`。
- 新增 [nginx.dev.conf](file:///d:/Agent/Trea/网站/deploy/nginx/nginx.dev.conf)：`/` 反代 5173（含 HMR WebSocket）、`/api` 反代 8080，供本机验证。
- 新增 [generate-self-signed-cert.ps1](file:///d:/Agent/Trea/网站/deploy/nginx/generate-self-signed-cert.ps1) 与 `mime.types`；自签证书输出到 `deploy/nginx/certs/`，私钥已在 `.gitignore` 中排除。
- [vite.config.ts](file:///d:/Agent/Trea/网站/frontend/vite.config.ts) 固定 `server.host=127.0.0.1`，避免 Windows 下 `localhost` 解析为 `::1` 导致 Nginx 502。
- 操作步骤、正式证书替换与 Windows 中文路径注意事项见 [运行文档](运行文档.md) 第 11 节。

### 2.7 第七轮：生产配置拆分与注册审核

**生产配置**

- 新增 [application-prod.yml](file:///d:/Agent/Trea/网站/backend/src/main/resources/application-prod.yml)：数据库连接全部使用 `${DB_*}` 占位符，无默认值，不自动建库。
- 新增 [ProdConfigEnvironmentPostProcessor.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/config/ProdConfigEnvironmentPostProcessor.java)：启用 `prod` profile 时，在容器创建前一次性校验 `DB_HOST/DB_PORT/DB_NAME/DB_USER/DB_PASSWORD`，缺失时直接失败并列出缺少项。
- 通过 [spring.factories](file:///d:/Agent/Trea/网站/backend/src/main/resources/META-INF/spring.factories) 注册该 EnvironmentPostProcessor。
- 本地默认配置保持不变；生产通过 `SPRING_PROFILES_ACTIVE=prod` 或 `--spring.profiles.active=prod` 启用。

**注册审核**

- [AppUser.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/entity/AppUser.java) 新增 `applyNote`、`reviewStatus`、`reviewNote`、`reviewedAt`；新增 [ReviewStatus.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/common/ReviewStatus.java)（PENDING/APPROVED/REJECTED）。
- 注册流程：`register` 只创建待审核账号并返回账号信息，**不签发 Token**；申请说明选填、≤200 字。
- 登录流程：待审核提示「账号正在审核中」，已拒绝提示「注册申请未通过审核：<原因>」；已签发 Token 在待审核/已拒绝状态下也会失效。
- 后台新增 `GET /admin/users/pending` 与 `PUT /admin/users/{id}/review`；[AdminService.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/service/AdminService.java) 只允许审核待审核账号，管理员账号不可被审核。
- 拒绝理由选填（≤200 字）：不填也能拒绝，填写后对方登录时可见。
- 审计新增 `APPROVE_USER`、`REJECT_USER`；[AdminView.vue](file:///d:/Agent/Trea/网站/frontend/src/views/AdminView.vue) 增加注册审批区块，展示申请说明与审核状态。
- 存量账号与引导管理员默认 `APPROVED`，升级不会被锁在门外。

### 2.8 第八轮：真路由与广场完善

**前端真路由**

- 新增 [router.ts](file:///d:/Agent/Trea/网站/frontend/src/router.ts)，改用 `createWebHistory`：`/login`、`/share/:token`、`/`、`/study`、`/personal`、`/tasks`、`/resources`、`/reviews`、`/metrics`、`/achievements`、`/plaza`、`/profile`、`/admin`。
- 路由守卫统一处理登录态与管理员权限；未登录跳 `/login?redirect=<原路径>`，非管理员访问 `/admin` 回 `/`；未知路径回总览。
- [App.vue](file:///d:/Agent/Trea/网站/frontend/src/App.vue) 使用 `RouterView`，按路由 meta 区分登录页/公开分享页与工作台外壳。
- Nginx 生产配置用 `try_files $uri $uri/ /index.html` 支持子路径刷新；分享链接改为 `${origin}/share/<token>`。

**广场分页与上传校验**

- 新增 [PageResult.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/dto/PageResult.java)：`items/page/size/total/hasMore`。
- Feed 分页：`GET /posts?sort=latest|hot&page=1&size=10`，`size` 上限 50；热门排序下推 SQL，不再全量加载后在内存排序。
- 评论分页：详情返回首页评论，新增 `GET /posts/{id}/comments?page=1&size=20`；前端「加载更多」。
- 上传校验：[PostImageStorage.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/service/PostImageStorage.java) 通过 magic bytes 识别 PNG/JPEG/WEBP，拒绝伪造 Content-Type 与超过 5MB 的文件。
- 发帖写库失败立即清理已写图片，并注册事务回滚兜底清理，避免孤儿文件。
- 管理员下架写入 `TAKE_DOWN_POST` 审计日志；未下架帖子重复下架直接成功。
- 全局异常处理新增 413（上传超限）、415（媒体类型不支持）、Multipart 解析错误与日期解析错误。
- CSP 去除 `script-src 'unsafe-inline'`；个人资料页密码提示改为 8-64 位且含字母数字。

### 2.9 第九轮：后台列表分页与指标 SQL 聚合

**后台列表分页**

- [AdminService.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/service/AdminService.java) 的 `listUsers` / `listPendingUsers` 与 [PostService.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/service/PostService.java) 的 `adminList` 改为 `page/size` 分页，返回 [PageResult.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/dto/PageResult.java)；`size` 上限 50，越界值归一化。
- `GET /admin/users`、`GET /admin/users/pending`、`GET /admin/posts` 接收 `page`（默认 1）、`size`（默认 10）；账号按 id 升序、待审核按注册时间升序、帖子按发布时间倒序。
- [AdminView.vue](file:///d:/Agent/Trea/网站/frontend/src/views/AdminView.vue) 三处列表改为「加载更多」并展示总条数。

**指标与看板 SQL 聚合**

- [TaskMapper.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/mapper/TaskMapper.java) 新增 `selectMetrics`：用一条条件聚合 SQL 算出今日/本周/上周学习时长、承诺完成率、计划执行率、时长完成率、估时偏差、活跃/逾期/顺延；`selectDailyStudyMinutes` 按 `DATE(completed_at)` 分组返回近 7 天曲线。
- [MetricsService.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/service/MetricsService.java) 不再加载当前用户全部任务，口径与原内存聚合逐条对齐（学习类任务、取消排除、到期分母只到今天、顺延只累加大于 0 的次数）。
- [DashboardService.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/service/DashboardService.java) 的今日任务/逾期/进行中改为带 `LIMIT` 的 SQL 排序查询，不再全表加载任务。

### 2.10 第十轮：跨标签页登录态一致性

**问题**：用户反馈用 demo 登录后发帖，作者显示为 Fuuiy。核验后帖子确实属于 Fuuiy 账号，后端按 `post.user_id` 取作者昵称的逻辑正确；根因是前端 Token 存在共享 `localStorage`，而当前用户只在标签页内存中，另一标签页切换账号后旧标签页仍显示原用户，但请求已使用新 Token。

**修复**：

- [session.ts](file:///d:/Agent/Trea/网站/frontend/src/api/session.ts) 导出 `TOKEN_KEY`。
- [auth.ts](file:///d:/Agent/Trea/网站/frontend/src/api/auth.ts) 监听 `storage` 事件：Token 变化时重新请求 `/api/auth/me` 同步用户；Token 被移除时清理登录态并触发统一 401 跳转。
- 后端与数据库不改，单标签页流程不变。

### 2.11 第十一轮：全方位黑盒测试（2026-12-02）

**方式**：独立数据库 `demo_audit`、后端 18080、前端 15173（代理 18080），未读写 `demo` 与 8080/5173。Node 脚本做接口与并发断言，MySQL 核对计数与唯一约束，无头浏览器核对指标页展示值。

**覆盖**：计划、任务、习惯、资料、复盘、指标、看板、分享、广场的正常与边界；未登录/普通用户/停用/待审核/被拒/管理员接口与跨账号读写；JSON `null`、畸形 JSON、超长文本、非法枚举、上传超限/伪造图片/路径穿越、404/405/415；并发点赞/评论/复盘；指标口径与页面一致性；375px 登录页截图。

**结论**：

- 核心业务、权限隔离、错误码、限流与失败锁定、注册审核、并发复盘、指标/看板口径、上传校验均通过。
- 新发现并被本轮修复：并发互动计数永久偏低（C10）、超大页码触发 500（B8）、复盘更新到已存在周期触发 500（B9）。
- 修复方式：计数改 `post` 表原子增减；分页统一 `page` 上限 10000 并返回 400「页码过大」；复盘更新捕获唯一键冲突返回 400。
- 复测：8 人并发点赞/收藏/评论后接口与数据库计数一致（8/8/7），5 个分页入口 `page=2147483647` 均 400，复盘冲突 400；Feed/评论/后台分页、复盘日/周/月覆盖回归通过；`mvn test` 207/207。
- 仍存在低级别问题：`createdAt` 纳秒/秒不一致（B10）、`view=` 空串与小写 `studyStatus` 的文档口径差异（D16）；A1、B6、B7、D6 复核仍存在。
- 明细见 [交付前审计.md](交付前审计.md) 第 0 节与第 4 节。

### 2.12 第十二轮：修复 C10 / B8 / B9（2026-12-02）

- **C10 并发互动计数**：[PostMapper.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/mapper/PostMapper.java) 新增 `adjustLikeCount/adjustFavoriteCount/adjustCommentCount` 原子更新；[PostService.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/service/PostService.java) 在插入/删除成功后 +1/-1，响应计数直接读 `post`。
- **B8 深页码 500**：`PostService` 与 `AdminService` 统一 `MAX_PAGE=10000`，超限返回 400「页码过大」。
- **B9 复盘周期冲突**：`ReviewService.update` 捕获 `DuplicateKeyException`，返回 400「该周期已有复盘，请直接编辑已有记录」。
- **复测**：独立库 `demo_audit` + 18080，8 账号并发点赞/收藏/评论计数与数据库行数一致（8/8/7）；5 个分页入口超大页码均 400；复盘冲突 400；Feed/评论/后台分页与复盘日/周/月覆盖回归通过；`mvn test` 207/207。
- **测试同步**：`PostServiceTest` 的点赞/收藏/评论用例改为断言原子计数调用与响应计数。
- 明细见 [交付前审计.md](交付前审计.md) 第 0.0 节。

### 2.12 第十二轮：真实环境验收与并发死锁修复

- 默认 profile 连接 `demo` 库，在 8080 实测：20 并发点赞、20 并发收藏、20 并发评论全部 200；接口 `likeCount=1` / `favoriteCount=1` / `commentCount=20` 与 `post_like` / `post_favorite` / `post_comment` 行数一致。
- 验收中发现并发收藏偶发 `DeadlockLoserDataAccessException`（只捕获 `DuplicateKeyException` 不够）；[PostLikeMapper.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/mapper/PostLikeMapper.java)、[PostFavoriteMapper.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/mapper/PostFavoriteMapper.java) 改为 `INSERT IGNORE`，按影响行数决定是否累加计数。
- `page=2147483647` 在广场、评论、后台三处列表均返回 400「页码过大」；复盘改到已占用周返回 400 且原记录不变。
- `mvn package` 207/207 通过；测试帖、图片、互动记录、测试复盘均已清理，前端 5173 与后端 8080 保持运行。

### 2.13 第十三轮：统一响应结构收口（2026-12-02）

**审计结论**：现有 `Result<T>` 信封 `{code,message,data}` 已被全部 Controller 采用，业务功能与前端解析方式无需改变；本轮只补齐契约边界，不调整成功/失败语义。

- [Result.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/common/Result.java)：新增 `error(int, message)` / `error(HttpStatus, message)`，`badRequest`、`unauthorized`、`forbidden`、`notFound`、`methodNotAllowed`、`payloadTooLarge`、`unsupportedMediaType`、`tooManyRequests`、`fail` 全部从 HTTP 状态派生 `code`，避免响应头与响应体漂移。
- 新增 [ApiErrorController.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/common/ApiErrorController.java)：兜底容器级 `/error` 转发，统一输出 `Result`，不再出现 Spring Boot 默认的 `{timestamp,status,error,path}`。
- 新增 [JacksonConfig.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/config/JacksonConfig.java)：`LocalDateTime` 统一序列化为 `yyyy-MM-ddTHH:mm:ss`，修复 B10「创建响应带纳秒、读回只有秒」。
- 新增 `ApiErrorControllerTest`、`JacksonConfigTest` 共 4 个用例；`mvn test` 36 个测试类 / 211 个用例全部通过。
- 文档同步：[接口说明](接口说明.md) 1.2 补充字段说明、适用范围与图片/`/error` 例外；[README](../README.md) 接口一览同步。

### 2.14 第十四轮：细化业务错误码（2026-12-02）

**设计**：统一信封 `code` 由「HTTP 状态码」改为「业务错误码」，HTTP 状态码继续承担传输语义；`message` 文案不变，前端现有提示逻辑不受影响。

- 新增 [ErrorCode.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/common/ErrorCode.java)：按域分段，`10xxx` 通用参数/登录账号、`12xxx` 后台账号管理、`20xxx` 任务、`21xxx` 计划、`22xxx` 习惯、`23xxx` 资料、`24xxx` 复盘、`25xxx` 分享、`26xxx` 广场、`27xxx` 图片、`30xxx` HTTP、`50xxx` 系统；每个错误码携带默认 HTTP 状态与文案。
- 新增 [BusinessException.java](file:///d:/Agent/Trea/网站/backend/src/main/java/com/example/demo/common/BusinessException.java)：继承 `IllegalArgumentException`，保持既有 catch 与 400 语义；全局异常处理优先识别并输出对应错误码。
- 改造 `AuthService`、`AdminService`、`HabitService`、`ShareService`、`ReviewService`、`ProfileService`、`PostService`、`PostImageStorage`、`PlanController`、`ResourceController`、`TaskController` 的校验分支；未覆盖的通用 `IllegalArgumentException` 统一回退 `10000`。
- `AuthFilter` 401/403/500 分别输出 `11000`/`11001`/`50000`；`ApiErrorController` 按状态映射 `10000`/`11000`/`11001`/`30000`/`30001`/`30002`/`30003`/`50000`。
- **前端适配**：`frontend/src/api/client.ts` 只判断 `code !== 0` 与 HTTP 401，不依赖具体错误码，无需改动；错误提示继续使用 `message`。
- 测试：更新 Controller 与异常处理测试中的错误码断言，并新增 `BusinessException` 错误码映射用例，`mvn test` **36 个测试类 / 212 个用例全部通过**；HTTP 状态断言保持不变。
- 文档：[接口说明](接口说明.md) 1.2 改为「HTTP 状态 + 业务错误码」双维度，并新增 1.2.1 完整错误码表；README、运行文档、交付前审计同步。

## 3. 验证结果汇总

| 项目 | 验证方式 | 结果 |
| --- | --- | --- |
| 后端测试 | `mvn test` | **212 / 212 通过**（36 个测试类） |
| 前端构建 | `npm run build`（含 `vue-tsc --noEmit`） | 通过，148 个模块，无类型错误 |
| 指标口径一致性 | 独立测试库 + 临时 JDBC 脚本 | 同一份数据下，旧内存聚合与新 SQL 聚合逐字段一致（fixture 用户 101/102 与 demo 存量用户 1） |
| 后台分页 | MockMvc 单测 + 运行期接口 | `page/size` 归一化、`total/hasMore`、第二页数据正确 |
| 鉴权 | `AuthFilterTest` + 认证/后台接口测试 | 401/403/公开路径/管理员放行均覆盖 |
| 注册审核 | `AuthServiceTest` / `AdminServiceTest` / `AdminControllerTest` | 待审核/通过/拒绝/拒绝理由选填/Token 失效均覆盖 |
| 多用户隔离 | Controller/Service 单测 | 计划、任务、习惯、资料、复盘、分享、广场均有归属校验 |
| 分享公开页 | `ShareServiceTest` + `ShareControllerTest` | 创建、公开快照、关闭后失效、他人不能关闭均覆盖 |
| 广场 | `PostServiceTest` / `PostControllerTest` / `PostImageStorageTest` | 分页、评论分页、点赞、收藏、评论、删帖、下架审计、magic bytes 均覆盖 |
| 全方位黑盒测试 | 独立库 + Node 脚本 + MySQL + 无头浏览器 | 核心流程/权限/异常/限流/并发复盘/指标口径通过；发现 C10、B8、B9、B10、D16 |
| 异常映射 | `GlobalExceptionHandlerTest` + Controller 测试 | 400/404/405/413/415/429/500 均覆盖；JSON `null` 请求体统一 400；Filter 数据库异常统一 500 |
| 并发与真实 IP | `PostServiceTest` / `ReviewServiceTest` / `ClientIpResolverTest` + 运行期脚本 | 并发点赞/收藏/复盘无 500；可信代理 `X-Forwarded-For` 按真实 IP 限流 |
| 生产配置 | 代码走查 + 启动前校验 + 启动守卫测试 | `prod` 缺变量直接失败；默认 profile 有 ERROR 强提示；`APP_ENV=production` 未启用 prod 时启动失败 |
| 文档一致性 | 人工核对代码与文档 | README、接口说明、运行文档、多 Agent 汇总与审计已按当前实现更新 |

## 4. 需要拍板的待定项

1. ~~管理员列表分页~~：已在第九轮完成（后台用户、待审核、帖子列表均分页）。
2. ~~互动计数并发失真~~：已改为原子增减（C10）；写放大仍存在（每次互动一次原子更新），是否进一步异步汇总视压测结果而定。
3. **剩余内存聚合**：`reviews/summary` 与 `achievements` 仍加载当前用户全部任务到内存聚合；`metrics` / `dashboard` 已在第九轮下推 SQL。
4. **分享记录范围**：`RECORD` 允许分享任意已完成任务（含个人计划），但卡片文案是「本次学习时长」；是否限制为学习类任务或调整文案？
5. **HTTPS 细节**：Nginx 已启用 HTTPS，但未设置 HSTS，默认使用自签证书；正式域名需要替换证书与 `server_name` 后再上线。
6. **测试短板**：真实库集成测试、时间注入（统一 `Clock`）、前端 E2E 仍未补齐。
7. **上传存储**：图片仍保存在本地磁盘，多实例共享、备份与对象存储方案未定。
8. **注册被拒后的再次申请**：当前拒绝后账号保留为 `REJECTED`，没有用户自助重新提交申请的入口。

## 5. 下一步建议

1. **先修异常与并发边界**：请求体为 `null` 时统一 400、Filter 异常统一 JSON、唯一键冲突按幂等/可读错误处理。
2. **生产加固**：明确 `prod` 启动方式并避免误连本地库，补 HSTS、正式证书与域名；确认代理 IP 策略。
3. **性能治理**：互动计数原子化、复盘摘要与学习成果聚合下推 SQL；继续压测 Feed 与看板。
4. **补齐测试**：真实库集成测试覆盖结构升级与索引；时间注入覆盖跨天/跨周/跨月；前端 E2E 覆盖注册审批、公开分享页与广场主流程。
5. **产品收尾**：统一 `RECORD` 分享语义，补充被拒账号的重新申请流程，评估图片对象存储与备份。

## 6. 写入边界说明

- 账号与后台线：`backend/.../auth`、`common`、`config`、`service/Auth*`、`service/AdminService`、`controller/Auth*`、`controller/Admin*`。
- 学习成果与分享线：`service/ProfileService`、`service/AchievementsService`、`service/ShareService`、`service/LearningStats`、`controller/Profile*`、`controller/Achievements*`、`controller/Share*`、`controller/PublicShare*`、前端 `ProfileView`、`AchievementsView`、`ShareView`、`utils/shareCard.ts`。
- 学习广场线：`entity/Post*`、`mapper/Post*`、`service/Post*`、`controller/PostController`、`controller/AdminPostController`、前端 `PlazaView`、`components/AuthImage.vue`。
- 路由与部署线：`frontend/src/router.ts`、`App.vue`、`LoginView.vue`、`deploy/nginx/`、`application-prod.yml`、`ProdConfigEnvironmentPostProcessor.java`、`spring.factories`。
- 测试与文档线：`backend/src/test/`、`docs/`、`README.md`。

本轮文档核对只改文档，未改业务代码。
