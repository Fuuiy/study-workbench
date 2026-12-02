package com.example.demo.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Locale;

/**
 * 启动配置守卫：避免生产环境忘记设置 SPRING_PROFILES_ACTIVE=prod 时静默回落到本地默认数据库。
 * <ul>
 *   <li>已启用 prod：正常启动，记录一行提示。</li>
 *   <li>显式设置 APP_ENV=production（或 prod）但未启用 prod：直接启动失败。</li>
 *   <li>其他情况：输出醒目的 ERROR 提示，说明当前使用的是本地默认数据源，并给出生产启动方式。</li>
 * </ul>
 */
@Component
@Order(0)
public class StartupConfigGuard implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(StartupConfigGuard.class);

    private final Environment environment;

    public StartupConfigGuard(Environment environment) {
        this.environment = environment;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (environment.acceptsProfiles(Profiles.of("prod"))) {
            log.info("已启用 prod 配置：数据库连接来自 DB_HOST / DB_PORT / DB_NAME / DB_USER / DB_PASSWORD");
            return;
        }
        String appEnv = environment.getProperty("APP_ENV", "").trim().toLowerCase(Locale.ROOT);
        if ("production".equals(appEnv) || "prod".equals(appEnv)) {
            throw new IllegalStateException("检测到 APP_ENV=" + appEnv
                    + "，但未启用 prod 配置。请设置 SPRING_PROFILES_ACTIVE=prod 并提供 "
                    + "DB_HOST / DB_PORT / DB_NAME / DB_USER / DB_PASSWORD 后重新启动，避免误连本地默认数据库。");
        }
        String url = environment.getProperty("spring.datasource.url", "未配置");
        String username = environment.getProperty("spring.datasource.username", "未配置");
        log.error("""
                ============================================================
                当前未启用 prod 配置，正在使用本地默认数据源：
                  url      = {}
                  username = {}
                如果这是生产环境，请立即停止，并设置 SPRING_PROFILES_ACTIVE=prod 以及
                DB_HOST / DB_PORT / DB_NAME / DB_USER / DB_PASSWORD 后重新启动。
                本地开发可忽略此提示。
                ============================================================""", url, username);
    }
}
