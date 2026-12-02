-- 个人学习工作台数据库初始化脚本（MySQL 8.0）
-- 执行：mysql -u root -p < backend/src/main/resources/db/init.sql
-- 说明：可重复执行；示例数据使用固定 id + INSERT IGNORE。

CREATE DATABASE IF NOT EXISTS demo
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE demo;

-- 登录账号：密码只保存 BCrypt 哈希
CREATE TABLE IF NOT EXISTS app_user
(
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    username      VARCHAR(32)  NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    display_name  VARCHAR(50)           DEFAULT NULL,
    apply_note    VARCHAR(200)          DEFAULT NULL COMMENT '注册申请说明，管理员审批时可见',
    is_admin      TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '管理员标记，由 APP_BOOTSTRAP_ADMIN_* 初始化',
    disabled      TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '停用后不能登录',
    review_status VARCHAR(16)  NOT NULL DEFAULT 'APPROVED' COMMENT 'PENDING/APPROVED/REJECTED，存量账号默认已通过',
    review_note   VARCHAR(255)          DEFAULT NULL COMMENT '拒绝原因或审核备注',
    reviewed_at   DATETIME              DEFAULT NULL COMMENT '审核时间',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_app_user_username (username)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='登录账号';

-- 登录令牌：只保存 Token 的 SHA-256 摘要
CREATE TABLE IF NOT EXISTS auth_token
(
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    token_hash VARCHAR(64) NOT NULL,
    user_id    BIGINT      NOT NULL,
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at DATETIME    NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_auth_token_hash (token_hash),
    KEY idx_auth_token_user (user_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='登录令牌';

-- 管理员操作审计日志
CREATE TABLE IF NOT EXISTS admin_audit_log
(
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    operator_id       BIGINT       NOT NULL,
    operator_username VARCHAR(32)  NOT NULL,
    action            VARCHAR(32)  NOT NULL COMMENT 'RESET_PASSWORD/DISABLE_USER/ENABLE_USER',
    target_id         BIGINT                DEFAULT NULL,
    target_username   VARCHAR(32)           DEFAULT NULL,
    detail            VARCHAR(255)          DEFAULT NULL,
    created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_admin_audit_created (created_at)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='管理员操作审计日志';

-- 学习成果分享：随机 token 公开只读，用户可随时关闭
CREATE TABLE IF NOT EXISTS share_link
(
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    user_id          BIGINT       NOT NULL,
    token            VARCHAR(64)  NOT NULL,
    share_type       VARCHAR(16)  NOT NULL COMMENT 'SKILL/RECORD/MONTH',
    title            VARCHAR(128) NOT NULL,
    subject          VARCHAR(50)           DEFAULT NULL,
    duration_minutes INT          NOT NULL DEFAULT 0,
    share_date       VARCHAR(16)           DEFAULT NULL,
    day_number       INT                   DEFAULT NULL,
    completed_tasks  INT                   DEFAULT NULL,
    streak_days      INT          NOT NULL DEFAULT 0,
    active           TINYINT(1)   NOT NULL DEFAULT 1,
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_share_link_token (token),
    KEY idx_share_link_user (user_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='学习成果分享链接';

-- 学习广场：帖子、图片、点赞、收藏、评论
CREATE TABLE IF NOT EXISTS post
(
    id             BIGINT        NOT NULL AUTO_INCREMENT,
    user_id        BIGINT        NOT NULL,
    content        VARCHAR(2000) NOT NULL,
    plan_id        BIGINT                 DEFAULT NULL,
    plan_title     VARCHAR(120)           DEFAULT NULL,
    study_status   VARCHAR(16)            DEFAULT NULL COMMENT 'ONGOING/COMPLETED',
    like_count     INT           NOT NULL DEFAULT 0,
    favorite_count INT           NOT NULL DEFAULT 0,
    comment_count  INT           NOT NULL DEFAULT 0,
    status         VARCHAR(16)   NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/REMOVED',
    created_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_post_user (user_id),
    KEY idx_post_status_created (status, created_at)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='学习广场帖子';

CREATE TABLE IF NOT EXISTS post_image
(
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    post_id      BIGINT       NOT NULL,
    file_name    VARCHAR(160) NOT NULL,
    content_type VARCHAR(60)  NOT NULL,
    size_bytes   BIGINT       NOT NULL DEFAULT 0,
    sort_order   INT          NOT NULL DEFAULT 0,
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_post_image_post (post_id),
    UNIQUE KEY uk_post_image_file (file_name)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='帖子图片';

CREATE TABLE IF NOT EXISTS post_like
(
    id         BIGINT   NOT NULL AUTO_INCREMENT,
    post_id    BIGINT   NOT NULL,
    user_id    BIGINT   NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_post_like_user (post_id, user_id),
    KEY idx_post_like_user (user_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='帖子点赞';

CREATE TABLE IF NOT EXISTS post_favorite
(
    id         BIGINT   NOT NULL AUTO_INCREMENT,
    post_id    BIGINT   NOT NULL,
    user_id    BIGINT   NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_post_favorite_user (post_id, user_id),
    KEY idx_post_favorite_user (user_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='帖子收藏';

CREATE TABLE IF NOT EXISTS post_comment
(
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    post_id    BIGINT       NOT NULL,
    user_id    BIGINT       NOT NULL,
    content    VARCHAR(500) NOT NULL,
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_post_comment_post (post_id),
    KEY idx_post_comment_user (user_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='帖子评论';

-- 计划：学习计划 + 个人计划（非职场）
CREATE TABLE IF NOT EXISTS plan
(
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    user_id      BIGINT                DEFAULT NULL COMMENT '所属账号',
    kind         VARCHAR(16)  NOT NULL COMMENT 'STUDY=学习计划 PERSONAL=个人计划',
    category     VARCHAR(32)  NOT NULL DEFAULT 'OTHER' COMMENT '考试/技能/阅读/写作/语言/证书/练习项目/习惯/兴趣/创作/生活/挑战',
    title        VARCHAR(128) NOT NULL,
    description  VARCHAR(1000)         DEFAULT NULL,
    target_date  DATE                  DEFAULT NULL COMMENT '目标日期/考试日期',
    weekly_hours DECIMAL(5, 1)         DEFAULT NULL COMMENT '每周投入小时',
    progress     INT          NOT NULL DEFAULT 0 COMMENT '进度 0-100',
    status       VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/PAUSED/DONE',
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_plan_kind (kind),
    KEY idx_plan_user (user_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='学习/个人计划';

-- 任务：计划日期与截止日期分开；预计与实际时长分开；取消不删除
CREATE TABLE IF NOT EXISTS task
(
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    user_id           BIGINT                DEFAULT NULL COMMENT '所属账号',
    name              VARCHAR(128) NOT NULL COMMENT '任务名称',
    type              VARCHAR(16)  NOT NULL DEFAULT 'STUDY' COMMENT 'STUDY/PERSONAL/HABIT/MATERIAL',
    subject           VARCHAR(50)  NOT NULL DEFAULT '未分类' COMMENT '学科/领域',
    plan_id           BIGINT                DEFAULT NULL COMMENT '关联计划',
    target            VARCHAR(128)          DEFAULT NULL COMMENT '关联目标（文本）',
    priority          VARCHAR(8)   NOT NULL DEFAULT 'MEDIUM' COMMENT 'HIGH/MEDIUM/LOW',
    is_focus          TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '今日重点，最多 3 个',
    planned_date      DATE                  DEFAULT NULL COMMENT '计划哪天做；为空=收集箱',
    due_date          DATE                  DEFAULT NULL COMMENT '硬截止，可选',
    estimated_minutes INT          NOT NULL DEFAULT 25 COMMENT '预计时长（分钟）',
    actual_minutes    INT          NOT NULL DEFAULT 0 COMMENT '实际时长（分钟），计时/补录',
    status            VARCHAR(16)  NOT NULL DEFAULT 'TODO' COMMENT 'TODO/DOING/DONE/CANCELLED',
    energy            VARCHAR(8)   NOT NULL DEFAULT 'MEDIUM' COMMENT 'LOW/MEDIUM/HIGH',
    postponed_count   INT          NOT NULL DEFAULT 0 COMMENT '顺延次数',
    notes             VARCHAR(1000)         DEFAULT NULL,
    created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at      DATETIME              DEFAULT NULL,
    PRIMARY KEY (id),
    KEY idx_task_planned (planned_date),
    KEY idx_task_due (due_date),
    KEY idx_task_status (status),
    KEY idx_task_plan (plan_id),
    KEY idx_task_user (user_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='任务清单';

-- 习惯：频率 + 打卡记录，不做断签惩罚
CREATE TABLE IF NOT EXISTS habit
(
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    user_id          BIGINT                 DEFAULT NULL COMMENT '所属账号',
    name             VARCHAR(100)  NOT NULL,
    type             VARCHAR(16)   NOT NULL DEFAULT 'BINARY' COMMENT 'BINARY/QUANTITY/DURATION',
    target_value     DECIMAL(10, 2)         DEFAULT NULL COMMENT '数量/时长目标',
    unit             VARCHAR(20)            DEFAULT NULL COMMENT '页、个、分钟',
    frequency_type   VARCHAR(16)   NOT NULL DEFAULT 'DAILY' COMMENT 'DAILY/WEEKLY_DAYS/WEEKLY_COUNT/INTERVAL',
    frequency_config VARCHAR(100)           DEFAULT NULL COMMENT '如 "1,3,5" 或 "3" 或 "2"',
    color            VARCHAR(20)            DEFAULT NULL,
    icon             VARCHAR(50)            DEFAULT NULL,
    archived         TINYINT(1)    NOT NULL DEFAULT 0,
    created_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_habit_archived (archived),
    KEY idx_habit_user (user_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='习惯';

CREATE TABLE IF NOT EXISTS habit_log
(
    id         BIGINT        NOT NULL AUTO_INCREMENT,
    user_id    BIGINT                 DEFAULT NULL COMMENT '所属账号',
    habit_id   BIGINT        NOT NULL,
    log_date   DATE          NOT NULL,
    value      DECIMAL(10, 2)         DEFAULT NULL COMMENT '数量/时长',
    status     VARCHAR(8)    NOT NULL DEFAULT 'DONE' COMMENT 'DONE/SKIPPED',
    note       VARCHAR(200)           DEFAULT NULL,
    created_at DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_habit_date (habit_id, log_date),
    KEY idx_habit_log_date (log_date),
    KEY idx_habit_log_user (user_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='习惯打卡';

-- 资料与笔记索引
CREATE TABLE IF NOT EXISTS resource
(
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    user_id    BIGINT                DEFAULT NULL COMMENT '所属账号',
    title      VARCHAR(128) NOT NULL,
    category   VARCHAR(16)  NOT NULL DEFAULT 'NOTE' COMMENT 'COURSE/NOTE/FILE/BOOK/IDEA/MISTAKE',
    url        VARCHAR(512)          DEFAULT NULL,
    note       VARCHAR(1000)         DEFAULT NULL,
    tags       VARCHAR(128)          DEFAULT NULL,
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_resource_category (category),
    KEY idx_resource_user (user_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='资料库';

-- 复盘：日/周/月，固定问题 + 心情/精力 + 自由补充
CREATE TABLE IF NOT EXISTS review
(
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    user_id      BIGINT                DEFAULT NULL COMMENT '所属账号',
    type         VARCHAR(8)   NOT NULL COMMENT 'DAY/WEEK/MONTH',
    period_start DATE         NOT NULL,
    period_end   DATE         NOT NULL,
    mood         TINYINT               DEFAULT NULL COMMENT '1-5',
    energy       TINYINT               DEFAULT NULL COMMENT '1-5',
    wins         VARCHAR(1000)         DEFAULT NULL COMMENT '收获/进展',
    blockers     VARCHAR(1000)         DEFAULT NULL COMMENT '卡点/阻碍',
    next_focus   VARCHAR(1000)         DEFAULT NULL COMMENT '明天/下周/下月重点',
    content      VARCHAR(1000)         DEFAULT NULL COMMENT '自由补充',
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_review_user_period (user_id, type, period_start),
    KEY idx_review_period_start (period_start),
    KEY idx_review_user (user_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='日/周/月复盘';

-- ===== 示例数据 =====
INSERT IGNORE INTO plan (id, kind, category, title, description, target_date, weekly_hours, progress, status)
VALUES (1, 'STUDY', '考试', 'Spring 认证备考', '以官方文档为主线，每周完成两章并做练习。', DATE_ADD(CURDATE(), INTERVAL 45 DAY), 6.0, 40, 'ACTIVE'),
       (2, 'STUDY', '阅读', '《认知觉醒》精读', '每天 30 分钟，读完一章写 300 字笔记。', DATE_ADD(CURDATE(), INTERVAL 30 DAY), 3.5, 20, 'ACTIVE'),
       (3, 'STUDY', '技能', 'TypeScript 类型体操', '每周 5 道泛型与条件类型练习。', DATE_ADD(CURDATE(), INTERVAL 60 DAY), 2.0, 10, 'ACTIVE'),
       (4, 'PERSONAL', '习惯', '早起晨读 30 天', '每天 7:00 起床，晨读 20 分钟并打卡。', DATE_ADD(CURDATE(), INTERVAL 30 DAY), 2.5, 10, 'ACTIVE'),
       (5, 'PERSONAL', '兴趣', '个人播客第一期', '记录学习心得，完成 15 分钟首期节目。', DATE_ADD(CURDATE(), INTERVAL 60 DAY), 1.5, 0, 'ACTIVE');

INSERT IGNORE INTO task (id, name, type, subject, plan_id, target, priority, is_focus, planned_date, due_date,
                         estimated_minutes, actual_minutes, status, energy, postponed_count, notes, created_at, completed_at)
VALUES (1, '完成 Spring 官方文档第 3 章练习', 'STUDY', '编程', 1, 'Spring 认证备考', 'HIGH', 1, CURDATE(), CURDATE(),
        60, 0, 'DOING', 'MEDIUM', 0, '重点看自动配置与条件装配', NOW(), NULL),
       (2, '精读《认知觉醒》第二章并写 300 字笔记', 'STUDY', '阅读', 2, '《认知觉醒》精读', 'MEDIUM', 0,
        DATE_SUB(CURDATE(), INTERVAL 1 DAY), DATE_SUB(CURDATE(), INTERVAL 1 DAY), 45, 55, 'DONE', 'HIGH', 0,
        '记下元认知的关键句', DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY)),
       (3, '背 50 个英语单词', 'STUDY', '英语', NULL, '英语词汇', 'HIGH', 1, CURDATE(), NULL, 25, 0, 'TODO', 'MEDIUM', 0,
        NULL, NOW(), NULL),
       (4, '整理晨读打卡表并打印', 'PERSONAL', '生活', 4, '早起晨读 30 天', 'LOW', 0, CURDATE(), CURDATE(), 20, 0, 'TODO',
        'LOW', 0, '打印后贴在书桌前', NOW(), NULL),
       (5, '完成 TypeScript 泛型练习 5 题', 'STUDY', '编程', 3, 'TypeScript 类型体操', 'HIGH', 0,
        DATE_ADD(CURDATE(), INTERVAL 1 DAY), DATE_ADD(CURDATE(), INTERVAL 2 DAY), 50, 0, 'TODO', 'MEDIUM', 0,
        '先做 extends 约束', NOW(), NULL),
       (6, '录制播客开场 3 分钟', 'PERSONAL', '兴趣', 5, '个人播客第一期', 'MEDIUM', 0,
        DATE_ADD(CURDATE(), INTERVAL 3 DAY), DATE_ADD(CURDATE(), INTERVAL 3 DAY), 30, 0, 'TODO', 'HIGH', 1,
        '先写提纲再录音', NOW(), NULL),
       (7, '把本周课程链接归档到资料库', 'MATERIAL', '资料', NULL, '资料整理', 'LOW', 0, NULL,
        DATE_ADD(CURDATE(), INTERVAL 1 DAY), 15, 0, 'TODO', 'LOW', 0, '收集箱示例', NOW(), NULL),
       (8, '补齐上周的错题整理', 'STUDY', '编程', 3, '错题整理', 'MEDIUM', 0,
        DATE_SUB(CURDATE(), INTERVAL 1 DAY), DATE_SUB(CURDATE(), INTERVAL 1 DAY), 30, 0, 'TODO', 'MEDIUM', 2,
        '已顺延两次，需要做决策', DATE_SUB(NOW(), INTERVAL 3 DAY), NULL),
       (9, '完成今日 25 分钟精读', 'STUDY', '阅读', 2, '《认知觉醒》精读', 'MEDIUM', 0, CURDATE(), NULL, 25, 30, 'DONE',
        'MEDIUM', 0, NULL, NOW(), NOW());

INSERT IGNORE INTO habit (id, name, type, target_value, unit, frequency_type, frequency_config, color, icon, archived)
VALUES (1, '晨读 20 分钟', 'DURATION', 20, '分钟', 'DAILY', NULL, '#2f6f5e', '书', 0),
       (2, '背单词', 'QUANTITY', 50, '个', 'WEEKLY_COUNT', '4', '#b45309', '词', 0),
       (3, '整理错题', 'BINARY', NULL, NULL, 'WEEKLY_DAYS', '3,6', '#7c3aed', '题', 0);

INSERT IGNORE INTO habit_log (id, habit_id, log_date, value, status, note)
VALUES (1, 1, DATE_SUB(CURDATE(), INTERVAL 1 DAY), 20, 'DONE', '早上读英语'),
       (2, 2, DATE_SUB(CURDATE(), INTERVAL 1 DAY), 50, 'DONE', NULL);

INSERT IGNORE INTO resource (id, title, category, url, note, tags)
VALUES (1, 'Spring Boot 官方文档', 'COURSE', 'https://spring.io/projects/spring-boot', '第 3 章重点：自动配置与条件装配',
        'Spring,课程'),
       (2, '《认知觉醒》', 'BOOK', NULL, '第二章：元认知，反思为什么走神', '阅读,成长'),
       (3, '泛型约束总是写错', 'MISTAKE', NULL, '重温 extends 与 keyof 的配合', 'TypeScript,错题'),
       (4, '播客开场灵感', 'IDEA', NULL, '用「最近学到的一件事」作为固定开头', '播客,灵感');

INSERT IGNORE INTO review (id, type, period_start, period_end, mood, energy, wins, blockers, next_focus, content)
VALUES (1, 'DAY', DATE_SUB(CURDATE(), INTERVAL 1 DAY), DATE_SUB(CURDATE(), INTERVAL 1 DAY), 4, 3,
        '读完了《认知觉醒》第二章，做了 6 道泛型练习。', '晚上刷手机时间偏多，练习中断了两次。',
        '明天先完成 Spring 第 3 章练习，再补完泛型题。', '把手机放到另一个房间。');

-- ===== 增量索引：兼容已存在的库（可重复执行；MySQL 8 不支持 ADD INDEX IF NOT EXISTS） =====
SET @ddl = (SELECT IF(COUNT(*) = 0,
        'ALTER TABLE habit ADD INDEX idx_habit_archived (archived)', 'SELECT 1')
    FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'habit' AND index_name = 'idx_habit_archived');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) = 0,
        'ALTER TABLE habit_log ADD INDEX idx_habit_log_date (log_date)', 'SELECT 1')
    FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'habit_log' AND index_name = 'idx_habit_log_date');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) = 0,
        'ALTER TABLE review ADD INDEX idx_review_period_start (period_start)', 'SELECT 1')
    FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'review' AND index_name = 'idx_review_period_start');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
