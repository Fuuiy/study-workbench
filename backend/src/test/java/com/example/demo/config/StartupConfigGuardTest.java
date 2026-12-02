package com.example.demo.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 启动配置守卫：prod 正常启动；APP_ENV=production 但未启用 prod 时显式失败；默认配置只给出强提示。
 */
class StartupConfigGuardTest {

    @Test
    @DisplayName("已启用 prod 时正常启动")
    void prodProfilePasses() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("prod");

        assertThatCode(() -> new StartupConfigGuard(environment).run(null))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("APP_ENV=production 但未启用 prod 时启动失败")
    void appEnvProductionWithoutProdProfileFails() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("APP_ENV", "production");

        assertThatThrownBy(() -> new StartupConfigGuard(environment).run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("SPRING_PROFILES_ACTIVE=prod");
    }

    @Test
    @DisplayName("本地默认配置启动时只输出强提示，不阻止启动")
    void defaultProfileOnlyWarns() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("spring.datasource.url", "jdbc:mysql://localhost:3306/demo")
                .withProperty("spring.datasource.username", "root");

        assertThatCode(() -> new StartupConfigGuard(environment).run(null))
                .doesNotThrowAnyException();
    }
}
