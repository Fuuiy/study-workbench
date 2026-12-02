package com.example.demo.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 启动时做幂等结构升级：建账号/令牌表，并给业务表补 user_id 列与索引。
 * 兼容未重新执行 init.sql 的旧库；数据库不可用时只记日志，不阻止应用启动。
 */
@Component
@Order(1)
public class SchemaMigration implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SchemaMigration.class);

    private static final List<String> BUSINESS_TABLES = List.of(
            "plan", "task", "habit", "habit_log", "resource", "review");

    private final JdbcTemplate jdbcTemplate;

    public SchemaMigration(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            jdbcTemplate.execute("""
                    CREATE TABLE IF NOT EXISTS app_user (
                        id            BIGINT       NOT NULL AUTO_INCREMENT,
                        username      VARCHAR(32)  NOT NULL,
                        password_hash VARCHAR(100) NOT NULL,
                        display_name  VARCHAR(50)           DEFAULT NULL,
                        apply_note    VARCHAR(200)          DEFAULT NULL,
                        is_admin      TINYINT(1)   NOT NULL DEFAULT 0,
                        disabled      TINYINT(1)   NOT NULL DEFAULT 0,
                        review_status VARCHAR(16)  NOT NULL DEFAULT 'APPROVED',
                        review_note   VARCHAR(255)          DEFAULT NULL,
                        reviewed_at   DATETIME              DEFAULT NULL,
                        created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        PRIMARY KEY (id),
                        UNIQUE KEY uk_app_user_username (username)
                    ) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='登录账号'
                    """);
            jdbcTemplate.execute("""
                    CREATE TABLE IF NOT EXISTS auth_token (
                        id         BIGINT      NOT NULL AUTO_INCREMENT,
                        token_hash VARCHAR(64) NOT NULL,
                        user_id    BIGINT      NOT NULL,
                        created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        expires_at DATETIME    NOT NULL,
                        PRIMARY KEY (id),
                        UNIQUE KEY uk_auth_token_hash (token_hash),
                        KEY idx_auth_token_user (user_id)
                    ) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='登录令牌'
                    """);
            jdbcTemplate.execute("""
                    CREATE TABLE IF NOT EXISTS share_link (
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
                    ) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='学习成果分享链接'
                    """);
            jdbcTemplate.execute("""
                    CREATE TABLE IF NOT EXISTS post (
                        id             BIGINT        NOT NULL AUTO_INCREMENT,
                        user_id        BIGINT        NOT NULL,
                        content        VARCHAR(2000) NOT NULL,
                        plan_id        BIGINT                 DEFAULT NULL,
                        plan_title     VARCHAR(120)           DEFAULT NULL,
                        study_status   VARCHAR(16)            DEFAULT NULL,
                        like_count     INT           NOT NULL DEFAULT 0,
                        favorite_count INT           NOT NULL DEFAULT 0,
                        comment_count  INT           NOT NULL DEFAULT 0,
                        status         VARCHAR(16)   NOT NULL DEFAULT 'ACTIVE',
                        created_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        PRIMARY KEY (id),
                        KEY idx_post_user (user_id),
                        KEY idx_post_status_created (status, created_at)
                    ) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='学习广场帖子'
                    """);
            jdbcTemplate.execute("""
                    CREATE TABLE IF NOT EXISTS post_image (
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
                    ) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='帖子图片'
                    """);
            jdbcTemplate.execute("""
                    CREATE TABLE IF NOT EXISTS post_like (
                        id         BIGINT   NOT NULL AUTO_INCREMENT,
                        post_id    BIGINT   NOT NULL,
                        user_id    BIGINT   NOT NULL,
                        created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        PRIMARY KEY (id),
                        UNIQUE KEY uk_post_like_user (post_id, user_id),
                        KEY idx_post_like_user (user_id)
                    ) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='帖子点赞'
                    """);
            jdbcTemplate.execute("""
                    CREATE TABLE IF NOT EXISTS post_favorite (
                        id         BIGINT   NOT NULL AUTO_INCREMENT,
                        post_id    BIGINT   NOT NULL,
                        user_id    BIGINT   NOT NULL,
                        created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        PRIMARY KEY (id),
                        UNIQUE KEY uk_post_favorite_user (post_id, user_id),
                        KEY idx_post_favorite_user (user_id)
                    ) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='帖子收藏'
                    """);
            jdbcTemplate.execute("""
                    CREATE TABLE IF NOT EXISTS post_comment (
                        id         BIGINT       NOT NULL AUTO_INCREMENT,
                        post_id    BIGINT       NOT NULL,
                        user_id    BIGINT       NOT NULL,
                        content    VARCHAR(500) NOT NULL,
                        created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        PRIMARY KEY (id),
                        KEY idx_post_comment_post (post_id),
                        KEY idx_post_comment_user (user_id)
                    ) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='帖子评论'
                    """);
            jdbcTemplate.execute("""
                    CREATE TABLE IF NOT EXISTS admin_audit_log (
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
                    ) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='管理员操作审计日志'
                    """);

            // 旧库升级：补管理员与停用标记
            if (!columnExists("app_user", "is_admin")) {
                jdbcTemplate.execute("ALTER TABLE app_user ADD COLUMN is_admin TINYINT(1) NOT NULL DEFAULT 0");
                log.info("app_user 已补充 is_admin 列");
            }
            if (!columnExists("app_user", "disabled")) {
                jdbcTemplate.execute("ALTER TABLE app_user ADD COLUMN disabled TINYINT(1) NOT NULL DEFAULT 0");
                log.info("app_user 已补充 disabled 列");
            }
            // 注册申请说明：用户注册时填写，管理员审批时可见
            if (!columnExists("app_user", "apply_note")) {
                jdbcTemplate.execute("ALTER TABLE app_user ADD COLUMN apply_note VARCHAR(200) DEFAULT NULL");
                log.info("app_user 已补充 apply_note 列");
            }
            // 注册审核：已有账号一律按已通过处理，避免升级后被锁在门外
            if (!columnExists("app_user", "review_status")) {
                jdbcTemplate.execute("ALTER TABLE app_user ADD COLUMN review_status VARCHAR(16) NOT NULL DEFAULT 'APPROVED'");
                log.info("app_user 已补充 review_status 列");
            }
            if (!columnExists("app_user", "review_note")) {
                jdbcTemplate.execute("ALTER TABLE app_user ADD COLUMN review_note VARCHAR(255) DEFAULT NULL");
            }
            if (!columnExists("app_user", "reviewed_at")) {
                jdbcTemplate.execute("ALTER TABLE app_user ADD COLUMN reviewed_at DATETIME DEFAULT NULL");
            }
            jdbcTemplate.update("UPDATE app_user SET review_status = 'APPROVED' "
                    + "WHERE review_status IS NULL OR review_status = ''");

            for (String table : BUSINESS_TABLES) {
                if (!tableExists(table)) {
                    continue;
                }
                if (!columnExists(table, "user_id")) {
                    jdbcTemplate.execute("ALTER TABLE `" + table + "` ADD COLUMN user_id BIGINT DEFAULT NULL");
                    log.info("表 {} 已补充 user_id 列", table);
                }
                String index = "idx_" + table + "_user";
                if (!indexExists(table, index)) {
                    jdbcTemplate.execute("ALTER TABLE `" + table + "` ADD INDEX " + index + " (user_id)");
                }
            }

            // 复盘唯一键改为「用户 + 类型 + 周期」，让不同用户能各自保存同一周期
            if (tableExists("review")) {
                if (indexExists("review", "uk_review_period")) {
                    jdbcTemplate.execute("ALTER TABLE review DROP INDEX uk_review_period");
                }
                if (!indexExists("review", "uk_review_user_period")) {
                    try {
                        jdbcTemplate.execute(
                                "ALTER TABLE review ADD UNIQUE KEY uk_review_user_period (user_id, type, period_start)");
                    } catch (RuntimeException e) {
                        log.warn("复盘唯一键创建失败（可能存在重复数据）：{}", e.getMessage());
                    }
                }
            }
        } catch (RuntimeException e) {
            log.warn("数据库结构升级未完成（数据库可能未启动）：{}", e.getMessage());
        }
    }

    private boolean tableExists(String table) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = ?",
                Integer.class, table);
        return count != null && count > 0;
    }

    private boolean columnExists(String table, String column) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.columns "
                        + "WHERE table_schema = DATABASE() AND table_name = ? AND column_name = ?",
                Integer.class, table, column);
        return count != null && count > 0;
    }

    private boolean indexExists(String table, String index) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.statistics "
                        + "WHERE table_schema = DATABASE() AND table_name = ? AND index_name = ?",
                Integer.class, table, index);
        return count != null && count > 0;
    }
}
