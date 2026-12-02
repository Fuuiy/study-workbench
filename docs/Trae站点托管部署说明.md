# Trae 站点托管部署说明

> 适用范围：把本仓库的**前端静态产物**发布到 Trae 站点托管，并说明后端 Spring Boot + MySQL 的上线方式。
> 本文只记录部署方式与平台能力，不改动业务代码。

## 1. 结论

| 问题 | 结论 |
| --- | --- |
| Trae 站点托管能部署什么 | 只支持两类：`StaticWeb`（静态文件）与 `FunctionWeb`（单个 Node.js 20 服务）。不支持 JVM / Spring Boot、MySQL、Docker、多服务组合、数据库迁移、后台常驻任务。 |
| 本项目前端能否部署 | 可以。`frontend/dist` 是确定性构建产物，曾成功发布；该站点已按要求下线删除，当前不在线。 |
| 后端能否部署到 Trae 站点 | 不能。Spring Boot 3.3 + MySQL 8.0 需要自备服务器（或云主机）运行 JVM 与数据库。 |
| 是否需要构建配置 | 静态托管不接受构建/运行配置，上传前必须在本地构建出 `dist`；部署配置固定为 `{}`。 |
| 能否配置接口代理 / rewrite | 不能。静态站点没有反向代理、`rewrite`、`try_files` 之类的配置项。 |
| 能否配置环境变量 | 不能（静态类型）。平台只在 FunctionWeb 的 Node.js 运行时支持环境变量；本项目不适用。 |
| 站点当前状态 | **已下线**（站点已删除，原地址 https://37n4j3v7b43da0omg70.traesite.cn 现在返回 404） |
| 接口不可用时的表现 | 页面静态资源正常，所有 `/api/**` 请求失败，登录与各页面数据显示错误提示，无法进入工作台（详见第 4 节）。 |

## 2. Trae 站点托管能力边界

### 2.1 支持的形态

| 形态 | 内容 | 适用性 |
| --- | --- | --- |
| StaticWeb | 直接可发布的静态文件，必须包含非空 `index.html`；上传前由本地完成构建 | **本项目前端使用此形态** |
| FunctionWeb | 单个 Node.js 20 应用，固定从 `public/`/构建输出启动，监听 8000 端口 | 不适用（后端是 Java） |

### 2.2 明确不支持的项

- 自定义构建命令、构建镜像、Java/Maven 构建。
- 运行期环境变量、配置文件注入、启动参数。
- 接口反向代理（无法把同域的 `/api` 转发到 8080）。
- 路由回退规则（单页应用 history 路由的 `fallback` 需平台支持，当前无该配置项）。
- 多进程/多服务、数据库、文件系统持久化。

> 静态站点没有“构建配置”这一步：`npm run build` 在本地完成，上传的是 `frontend/dist` 的内容；部署执行配置只能为空对象。

### 2.3 访问控制

站点只有两种可见性：**仅自己可见**（默认）与**所有人可见**。私有站点会先跳转 Trae 账号登录，未登录访问一律 307 到登录页（下线前实测 `/`、`/assets/*`、`/tasks` 均如此）。

## 3. 本次部署与下线记录

### 3.1 部署信息（历史记录）

| 项 | 值 |
| --- | --- |
| 站点名称 | 个人学习工作台 |
| 站点 ID | `37n4j3v7b43da0omg70` |
| 访问地址 | https://37n4j3v7b43da0omg70.traesite.cn |
| 可见性 | 仅自己可见（private） |
| 部署 ID | `dep_6b0ee6307bc9a390f18cb91c` |
| 部署状态 | 成功（succeeded） |
| 上传内容 | `index.html`、`assets/index-BeRluOBN.js`、`assets/index-BshzhaB4.css` |
| 总体积 | 307,631 字节（3 个文件） |
| 上传来源 | `frontend/dist` 现有构建产物，未重新打包 |
| 当前状态 | **已下线**（站点已删除，记录见 3.2） |

> 该站点已于 2026-12-01 按要求下线删除；下表为当时的上线记录，仅用于复盘与重新上线参考。

说明：

- 站点绑定的是 Trae 当前项目；中文源码路径不影响上传（本次从 `d:\Agent\Trea\网站\frontend\dist` 复制后上传）。
- 部署过程只复制构建产物到系统临时目录再上传，仓库与业务代码均未被修改。
- 私有站点的链接分享给他人后，对方需要用有权限的 Trae 账号登录才能打开；需要匿名访问时改为“所有人可见”。

### 3.2 下线记录

| 项 | 值 |
| --- | --- |
| 操作 | 删除站点（`sites delete`），同时停止发布并释放资源 |
| 下线操作 ID | `dep_6b0ee7b9b686dc8b59f9f3da`（operation_type=3 offline，状态 succeeded，release_status=offline） |
| 下线时间 | 2026-12-01 23:28（Asia/Shanghai） |
| 站点查询 | `sites list` 返回空列表；`sites get` 返回 `SERVICE_993500 deploy target not found` |
| 地址验证 | 原地址 `/`、`/assets/index-BshzhaB4.css`、`/tasks` 均返回 **HTTP 404**，站点不再可访问 |

本地代码、`frontend/dist` 构建产物与仓库文件均未改动；下线只影响 Trae 平台上的部署实例。

### 3.3 重新上线步骤（需新建站点）

原站点已删除，原站点 ID `37n4j3v7b43da0omg70` 与地址均不可复用；重新上线会分配新的站点 ID 和访问地址：

1. 在 `frontend` 目录重新构建：

   ```powershell
   cd "d:\Agent\Trea\网站\frontend"
   npm run build
   ```

   构建会先执行 `vue-tsc --noEmit`，类型检查失败则不会产出新的 `dist`。

2. 新建站点（推荐在 Trae 会话中让 Agent 使用部署 Skill 完成；Windows 手工调用需经 `cmd.exe`）：

   ```powershell
   $cli = "C:\Users\<用户名>\.trae-cn\plugins\trae-remote-official\deployment\0.0.43\skills\deployment\bin\win32-x64\trae-deploy.exe"
   cmd.exe /d /s /c "`"$cli`" sites create --name `"个人学习工作台`" --description `"源码d:/Agent/Trea/网站；前端frontend；构建产物frontend/dist；入口index.html；后端SpringBoot独立部署，不在本静态站内。`""
   ```

3. 用返回的新站点 ID 创建部署：

   ```powershell
   cmd.exe /d /s /c "`"$cli`" deployments create --site-id <新站点ID> --title `"前端静态部署`" --description `"上传frontend/dist构建产物`" --type static-web --source-dir <临时目录> --execution-config <值为{}的json文件> --app-tags 101,123,201"
   ```

   其中 `--source-dir` 必须是系统临时目录，且其中 `public/index.html` 非空；`--execution-config` 指向内容为 `{}` 的 JSON 文件。参数值避免包含空格与括号，Windows 下用双引号包裹容易被 `cmd.exe` 二次解析。

4. 查看状态：`deployments wait --deployment-id <ID>`、`deployments list --site-id <新站点ID>`。

### 3.4 重新上线后的可见性调整

```powershell
cmd.exe /d /s /c "`"$cli`" sites update-config --site-id <新站点ID> --access-policy public"
```

改为 `public` 后，任何拿到链接的人都能访问；该操作只影响访问控制，不需要重新部署。

## 4. 只部署静态站点时的实际表现（接口不可用）

> 以下为站点在线期间的观察与按代码推导的表现；站点已下线，但这些平台约束在下一次上线时同样成立。

### 4.1 请求链路

前端所有接口都使用**相对路径** `/api/**`（见 `frontend/src/api/client.ts`、`api/auth.ts` 等），没有 `VITE_` 环境变量或可配置的 `baseURL`。静态站点域名下不存在后端，`/api/**` 不会被转发到 `127.0.0.1:8080`：

- 静态页面本身（HTML/CSS/JS）正常加载、路由跳转正常；
- 任何数据请求都落到 Trae 站点的静态文件服务（或返回 404，或按平台回退返回 `index.html`）；
- 由于页面是 HTTPS，即使把地址改成 `http://<IP>:8080` 也会被浏览器按混合内容拦截，且 CSP `connect-src 'self'` 只允许同源请求。

### 4.2 用户看到的现象

| 场景 | 表现 |
| --- | --- |
| 打开站点根路径 | 无本地 Token，路由守卫跳转 `/login`，登录页外观正常 |
| 点击“进入工作台” | POST `/api/auth/login` 失败：若平台返回 404，提示“请求失败（HTTP 404）”；若平台把未知路径回退成 `index.html`（200），JSON 解析失败，提示“返回数据格式异常，请稍后重试”。无法登录 |
| 直接打开 `/tasks`、`/plaza` 等深链 | 若平台对未知路径回退到 `index.html`，前端可正常启动并跳登录页；若平台直接 404，则页面打不开（history 路由缺少回退）。本次因站点私有、请求先跳登录，未能对线上回退行为做匿名验证 |
| 打开公开分享页 `/share/<token>` | 外壳可加载，`/api/public/shares/...` 失败，页面进入错误状态，不显示分享内容 |
| 浏览器存在其他来源的 Token | `localStorage` 按源隔离，新域名下没有 Token，仍按未登录处理 |
| 接口网络层不可达（如本地开发未启动后端） | 前端统一提示“无法连接后端服务，请确认后端已启动（默认 http://localhost:8080）” |

数据页的加载失败由 `StatePanel` 以错误面板展示接口返回的 message，不会白屏；401 逻辑（清 Token 并跳登录）在纯静态站上不会触发，因为请求得到的是 404 或 HTML，而不是 401。

### 4.3 CSP 带来的额外限制

`index.html` 的 meta CSP 与 `vite.config.ts`、`deploy/nginx/nginx.prod.conf` 中的策略一致，`connect-src` 只有 `'self' ws: wss:`。因此：

- 同源反向代理方案不受影响；
- 若前端改为跨域直连后端（`https://api.example.com`），浏览器会先被 CSP 拦截，必须同时修改 CSP 并重新构建。

## 5. 后端上线方案

### 5.1 运行环境

| 项 | 要求 |
| --- | --- |
| JDK | 17（`pom.xml` 中 `java.version=17`） |
| 应用 | `backend/target/demo-backend-0.0.1-SNAPSHOT.jar`（Spring Boot 3.3.5 可执行 jar） |
| 数据库 | MySQL 8.0，先执行 `db/init.sql` 建库建表（生产不会自动建库） |
| Profile | `prod`（`SPRING_PROFILES_ACTIVE=prod`） |
| 必需环境变量 | `DB_HOST`、`DB_PORT`、`DB_NAME`、`DB_USER`、`DB_PASSWORD`（缺失会启动失败，无默认值） |
| 监听 | `8080`，context-path `/api` |
| 上传目录 | `APP_UPLOAD_DIR` 指向持久化绝对路径（默认 `./data/uploads`，重启不丢需固定） |
| 首次初始化 | 首次可用 `SQL_INIT_MODE=always` 启动一次执行 `db/init.sql`，之后改回 `never` |
| 初始管理员 | `APP_BOOTSTRAP_ADMIN_USERNAME`、`APP_BOOTSTRAP_ADMIN_PASSWORD`（仅系统无管理员时创建） |
| HTTPS | 必须有。Trae 站点是 HTTPS，浏览器不允许其调用 HTTP 接口（混合内容） |

启动示例：

```powershell
$env:SPRING_PROFILES_ACTIVE = "prod"
$env:DB_HOST = "<mysql 主机>"
$env:DB_PORT = "3306"
$env:DB_NAME = "demo"
$env:DB_USER = "<账号>"
$env:DB_PASSWORD = "<密码>"
$env:APP_UPLOAD_DIR = "D:\app\data\uploads"
java -jar demo-backend-0.0.1-SNAPSHOT.jar
```

### 5.2 两种可行拓扑

**方案 A：整站自建（推荐，前端零改动）**

```
浏览器 ──HTTPS──> Nginx(443) ──静态──> frontend/dist
                        └──/api──> Spring Boot 127.0.0.1:8080 ──> MySQL
```

直接沿用仓库现有 `deploy/nginx/nginx.prod.conf`：它已经包含静态托管、`/api` 反代、`try_files` history 回退、HTTPS、gzip、静态缓存与按 IP 限流。Trae 站点可保留作演示/预览，不参与正式环境。

**方案 B：Trae 托管前端 + 公网后端**

前提：后端有独立公网域名与有效 HTTPS 证书，MySQL 不对公网暴露。

需要处理的三个问题：

1. **接口地址**：前端写死相对 `/api`，没有环境变量入口。要么在 Trae 站点前加一层同域网关（把 `/api` 转发到后端），前端仍不改；要么改前端支持 `VITE_API_BASE_URL`（属于代码改动，本次未做）。
2. **CSP**：`connect-src` 需加入后端域名，并重新构建。
3. **CORS**：后端当前没有 CORS 配置，跨域请求（含 `Authorization: Bearer`、multipart 上传）会被浏览器拒绝；同域反代则不需要。

因此方案 B 在“不改代码”的约束下，实际等价于：**Trae 静态站 + 同域反向代理（网关/Worker）转发 `/api` 到后端**。没有网关时，前端只能保持“纯静态展示”。

### 5.3 与现有 Nginx 配置配合

`deploy/nginx/nginx.prod.conf` 的关键行为（已与前端约束对齐）：

- `root ../../frontend/dist`：直接托管构建产物；
- `location /api/` → `http://backend`（`127.0.0.1:8080`，保留 `/api` 前缀）；
- `location /` → `try_files $uri $uri/ /index.html`：history 路由刷新不 404；
- `limit_req`：普通接口 10 r/s、登录/注册 2 r/s；
- `client_max_body_size 50m`：与后端 multipart 上限一致；
- 响应头 CSP 与 `index.html`、`vite.config.ts` 一致。

启动/校验（Windows 便携版）：

```powershell
& "D:\Tool\nginx\nginx.exe" -p "d:\Agent\Trea\网站\deploy\nginx" -c nginx.prod.conf -t
& "D:\Tool\nginx\nginx.exe" -p "d:\Agent\Trea\网站\deploy\nginx" -c nginx.prod.conf
& "D:\Tool\nginx\nginx.exe" -p "d:\Agent\Trea\网站\deploy\nginx" -c nginx.prod.conf -s reload
```

注意：Windows 版 Nginx 不识别中文路径，可参照 `docs/运行文档.md` 第 11.3 节的目录联接方式，或把仓库放到纯英文路径。

### 5.4 接口地址是否需要改

- **推荐：不改。** 用同域反代（方案 A）或同域网关（方案 B），前端继续请求相对 `/api`。
- 只有在“前端与后端必须跨域、且不加网关”时才需要改前端：新增 `VITE_API_BASE_URL` 并在 `client.ts` 拼接、更新 `index.html`/Vite/Nginx 的 CSP `connect-src`、后端增加 CORS 允许源，然后重新构建上传。这属于业务代码改动，本次未执行。

## 6. 常见问题

| 现象 | 原因与处理 |
| --- | --- |
| 重新上线后打开链接跳到 Trae 登录页 | 站点默认为“仅自己可见”；需要匿名访问时按 3.4 执行 `sites update-config --access-policy public` |
| 登录按钮报“请求失败（HTTP 404）” | 静态站没有后端；`/api` 未反代。按第 5 节部署后端并同域反代 |
| 登录按钮报“返回数据格式异常” | 平台把 `/api/**` 回退成了 HTML，JSON 解析失败；同上，需要真实后端 |
| 刷新 `/tasks`、`/plaza` 打不开 | 静态托管无 history 回退；改用 Nginx（已含 `try_files`）或改 hash 路由（代码改动） |
| 浏览器报混合内容 | HTTPS 页面不能调用 HTTP 后端；给后端配 HTTPS |
| 浏览器报 CORS | 跨域直连且后端未开 CORS；改为同域反代 |
| 浏览器控制台报 CSP 拦截 | `connect-src` 只有 `'self'`；跨域方案需改 CSP 并重新构建 |
| 上传图片/附件失败 | 确认 `APP_UPLOAD_DIR` 可写且持久化；Nginx 与后端上限均为 50MB |

## 7. 变更与下线范围

- 新增本文档；上线后按要求将 Trae 站点删除下线，并在此记录下线结果。
- 未修改任何业务代码、构建配置与 Nginx 配置；上线时仅复制既有 `frontend/dist` 产物，下线不影响本地代码与构建产物。
