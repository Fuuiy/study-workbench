package com.example.demo.service;

import com.example.demo.common.RateLimitException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 登录 / 注册限流与失败锁定规则。
 */
class AuthAttemptServiceTest {

    private final MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
    private final AuthAttemptService service = new AuthAttemptService(clock);

    @Test
    @DisplayName("同一 IP 5 分钟内第 11 次登录尝试被限流")
    void loginIpLimit() {
        for (int i = 0; i < 10; i++) {
            service.checkLoginAllowed("10.0.0.1", "user" + i);
        }
        assertThatThrownBy(() -> service.checkLoginAllowed("10.0.0.1", "user10"))
                .isInstanceOf(RateLimitException.class)
                .hasMessageContaining("频繁");

        clock.advance(Duration.ofMinutes(6));
        assertThatCode(() -> service.checkLoginAllowed("10.0.0.1", "user10")).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("同一用户名连续失败 5 次后锁定 15 分钟")
    void loginLocksAfterFailures() {
        for (int i = 0; i < 5; i++) {
            service.recordLoginFailure("alice");
        }
        assertThatThrownBy(() -> service.checkLoginAllowed("10.0.0.2", "alice"))
                .isInstanceOf(RateLimitException.class)
                .hasMessageContaining("15 分钟");

        clock.advance(Duration.ofMinutes(16));
        assertThatCode(() -> service.checkLoginAllowed("10.0.0.2", "alice")).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("登录成功后清除失败计数")
    void successfulLoginClearsFailures() {
        for (int i = 0; i < 4; i++) {
            service.recordLoginFailure("bob");
        }
        service.clearLoginFailures("bob");
        service.recordLoginFailure("bob");
        assertThatCode(() -> service.checkLoginAllowed("10.0.0.3", "bob")).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("同一 IP 1 小时内第 6 次注册尝试被限流")
    void registerIpLimit() {
        for (int i = 0; i < 5; i++) {
            service.checkRegisterAllowed("10.0.0.4");
        }
        assertThatThrownBy(() -> service.checkRegisterAllowed("10.0.0.4"))
                .isInstanceOf(RateLimitException.class)
                .hasMessageContaining("频繁");

        clock.advance(Duration.ofHours(2));
        assertThatCode(() -> service.checkRegisterAllowed("10.0.0.4")).doesNotThrowAnyException();
    }

    /**
     * 可手动推进的时钟，用于验证锁定窗口过期。
     */
    private static final class MutableClock extends Clock {
        private Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        private void advance(Duration duration) {
            instant = instant.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
