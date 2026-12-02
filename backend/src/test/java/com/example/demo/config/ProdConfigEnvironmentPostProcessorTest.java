package com.example.demo.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 生产配置启动前校验：prod 缺变量失败，变量齐全放行，非 prod 不校验。
 */
class ProdConfigEnvironmentPostProcessorTest {

    private final ProdConfigEnvironmentPostProcessor processor = new ProdConfigEnvironmentPostProcessor();

    @Test
    @DisplayName("prod 缺少数据库变量时启动前失败并列出缺失项")
    void prodMissingVariablesFails() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("prod");
        environment.withProperty("DB_HOST", "127.0.0.1");

        assertThatThrownBy(() -> processor.postProcessEnvironment(environment, null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("DB_PORT")
                .hasMessageContaining("DB_PASSWORD");
    }

    @Test
    @DisplayName("prod 数据库变量齐全时通过")
    void prodCompleteVariablesPass() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("prod");
        environment.withProperty("DB_HOST", "127.0.0.1")
                .withProperty("DB_PORT", "3306")
                .withProperty("DB_NAME", "demo")
                .withProperty("DB_USER", "app")
                .withProperty("DB_PASSWORD", "secret");

        assertThatCode(() -> processor.postProcessEnvironment(environment, null))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("非 prod 配置不做必需变量校验")
    void nonProdSkipsValidation() {
        MockEnvironment environment = new MockEnvironment();

        assertThatCode(() -> processor.postProcessEnvironment(environment, null))
                .doesNotThrowAnyException();
    }
}
