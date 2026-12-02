package com.example.demo.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.Profiles;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 生产环境启动前校验：prod 配置里的数据库连接全部来自环境变量，这里在容器创建之前
 * 一次性检查所有必需变量，缺任何一个都直接失败，并给出明确的中文提示，
 * 避免落到 Spring 的 “Could not resolve placeholder” 或误连本机默认库。
 * 本地默认配置（非 prod）不受影响。
 */
public class ProdConfigEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    static final List<String> REQUIRED_ENV_VARIABLES = List.of(
            "DB_HOST", "DB_PORT", "DB_NAME", "DB_USER", "DB_PASSWORD");

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        if (!environment.acceptsProfiles(Profiles.of("prod"))) {
            return;
        }
        List<String> missing = REQUIRED_ENV_VARIABLES.stream()
                .filter(name -> !StringUtils.hasText(environment.getProperty(name)))
                .collect(Collectors.toList());
        if (!missing.isEmpty()) {
            throw new IllegalStateException(buildMessage(missing));
        }
    }

    private String buildMessage(List<String> missing) {
        String newline = System.lineSeparator();
        return "生产环境（prod）缺少必需的环境变量：" + String.join(", ", missing) + "。" + newline
                + "生产配置不会使用任何默认数据库连接信息，请在启动前设置这些变量，例如：" + newline
                + "  $env:DB_HOST=\"127.0.0.1\"; $env:DB_PORT=\"3306\"; $env:DB_NAME=\"demo\"; "
                + "$env:DB_USER=\"app\"; $env:DB_PASSWORD=\"你的密码\"" + newline
                + "设置后重新启动，详见 docs/运行文档.md 的「生产环境配置」章节。";
    }

    @Override
    public int getOrder() {
        // 等 application.yml / application-prod.yml 都加载完再校验
        return Ordered.LOWEST_PRECEDENCE;
    }
}
