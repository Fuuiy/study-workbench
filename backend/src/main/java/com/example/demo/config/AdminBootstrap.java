package com.example.demo.config;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.demo.common.PasswordPolicy;
import com.example.demo.common.ReviewStatus;
import com.example.demo.entity.AppUser;
import com.example.demo.mapper.AppUserMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 初始管理员引导：系统没有管理员时，用环境变量 APP_BOOTSTRAP_ADMIN_USERNAME /
 * APP_BOOTSTRAP_ADMIN_PASSWORD 创建（或提升）一个管理员。
 * 注册接口不再授予管理员，因此不存在“首个注册者先到先得”和并发抢注的问题；
 * 未配置环境变量时只告警，不自动把任何注册账号升级为管理员。
 */
@Component
@Order(2)
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final AppUserMapper userMapper;
    private final String username;
    private final String password;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public AdminBootstrap(AppUserMapper userMapper,
                          @Value("${app.bootstrap-admin.username:}") String username,
                          @Value("${app.bootstrap-admin.password:}") String password) {
        this.userMapper = userMapper;
        this.username = username;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        Long adminCount = userMapper.selectCount(
                Wrappers.lambdaQuery(AppUser.class).eq(AppUser::getIsAdmin, true));
        if (adminCount != null && adminCount > 0) {
            return;
        }

        String name = username == null ? "" : username.trim();
        if (name.isEmpty() || password == null || password.isBlank()) {
            log.warn("当前没有任何管理员账号。请设置环境变量 APP_BOOTSTRAP_ADMIN_USERNAME / "
                    + "APP_BOOTSTRAP_ADMIN_PASSWORD 后重启，系统会创建初始管理员");
            return;
        }
        try {
            PasswordPolicy.validate(password);
        } catch (IllegalArgumentException e) {
            log.error("APP_BOOTSTRAP_ADMIN_PASSWORD 不符合密码策略：{}", e.getMessage());
            return;
        }

        try {
            AppUser existing = userMapper.selectOne(Wrappers.lambdaQuery(AppUser.class)
                    .eq(AppUser::getUsername, name)
                    .last("LIMIT 1"));
            if (existing != null) {
                existing.setIsAdmin(true);
                existing.setDisabled(false);
                // 引导管理员视为已通过审核，不会被注册审批锁在外面
                existing.setReviewStatus(ReviewStatus.APPROVED);
                existing.setReviewNote(null);
                userMapper.updateById(existing);
                log.info("已将已存在账号 {} 提升为管理员", name);
                return;
            }
            AppUser admin = new AppUser();
            admin.setUsername(name);
            admin.setPasswordHash(passwordEncoder.encode(password.trim()));
            admin.setDisplayName(name);
            admin.setIsAdmin(true);
            admin.setDisabled(false);
            admin.setReviewStatus(ReviewStatus.APPROVED);
            admin.setCreatedAt(LocalDateTime.now());
            userMapper.insert(admin);
            log.info("已通过环境变量创建初始管理员 {}", name);
        } catch (RuntimeException e) {
            log.warn("初始管理员创建失败：{}", e.getMessage());
        }
    }
}
