package com.example.demo.config;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.demo.entity.AuthToken;
import com.example.demo.mapper.AuthTokenMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 定时清理过期登录令牌，避免 auth_token 表无限增长。
 * 默认每小时执行一次，可用 app.token-cleanup.fixed-delay-ms 调整。
 */
@Component
public class TokenCleanupTask {

    private static final Logger log = LoggerFactory.getLogger(TokenCleanupTask.class);

    private final AuthTokenMapper tokenMapper;

    public TokenCleanupTask(AuthTokenMapper tokenMapper) {
        this.tokenMapper = tokenMapper;
    }

    @Scheduled(fixedDelayString = "${app.token-cleanup.fixed-delay-ms:3600000}",
            initialDelayString = "${app.token-cleanup.initial-delay-ms:60000}")
    public void cleanupExpiredTokens() {
        int removed = tokenMapper.delete(Wrappers.lambdaQuery(AuthToken.class)
                .lt(AuthToken::getExpiresAt, LocalDateTime.now()));
        if (removed > 0) {
            log.info("已清理 {} 条过期登录令牌", removed);
        }
    }
}
