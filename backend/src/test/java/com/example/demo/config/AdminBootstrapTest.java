package com.example.demo.config;

import com.example.demo.entity.AppUser;
import com.example.demo.mapper.AppUserMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 初始管理员引导：只在没有管理员且配置了环境变量时创建；注册接口不再授予管理员。
 */
@ExtendWith(MockitoExtension.class)
class AdminBootstrapTest {

    @Mock
    private AppUserMapper userMapper;

    @Test
    @DisplayName("已有管理员时不创建任何账号")
    void skipsWhenAdminExists() {
        when(userMapper.selectCount(any())).thenReturn(1L);

        new AdminBootstrap(userMapper, "root", "root12345").run(null);

        verify(userMapper, never()).insert(any(AppUser.class));
    }

    @Test
    @DisplayName("没有管理员且配置了环境变量时创建管理员")
    void createsAdminFromEnvironment() {
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(userMapper.selectOne(any())).thenReturn(null);

        new AdminBootstrap(userMapper, "root", "root12345").run(null);

        ArgumentCaptor<AppUser> captor = ArgumentCaptor.forClass(AppUser.class);
        verify(userMapper).insert(captor.capture());
        AppUser admin = captor.getValue();
        assertThat(admin.getUsername()).isEqualTo("root");
        assertThat(admin.getIsAdmin()).isTrue();
        assertThat(admin.getDisabled()).isFalse();
        assertThat(admin.getReviewStatus()).isEqualTo("APPROVED");
        assertThat(new BCryptPasswordEncoder().matches("root12345", admin.getPasswordHash())).isTrue();
    }

    @Test
    @DisplayName("没有管理员但未配置环境变量时只告警，不创建账号")
    void warnsWhenNotConfigured() {
        when(userMapper.selectCount(any())).thenReturn(0L);

        new AdminBootstrap(userMapper, "", "").run(null);

        verify(userMapper, never()).insert(any(AppUser.class));
    }

    @Test
    @DisplayName("配置的初始管理员密码不符合强度要求时不创建账号")
    void rejectsWeakBootstrapPassword() {
        when(userMapper.selectCount(any())).thenReturn(0L);

        new AdminBootstrap(userMapper, "root", "123").run(null);

        verify(userMapper, never()).insert(any(AppUser.class));
    }
}
