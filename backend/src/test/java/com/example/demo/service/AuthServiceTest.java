package com.example.demo.service;

import com.example.demo.common.ReviewStatus;
import com.example.demo.dto.AuthResponse;
import com.example.demo.dto.UserDto;
import com.example.demo.entity.AppUser;
import com.example.demo.entity.AuthToken;
import com.example.demo.mapper.AppUserMapper;
import com.example.demo.mapper.AuthTokenMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 注册 / 登录 / Token 校验的核心规则：密码只存哈希、用户名唯一、注册不授予管理员、注销全部 Token。
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private AppUserMapper userMapper;

    @Mock
    private AuthTokenMapper tokenMapper;

    @Mock
    private JdbcTemplate jdbcTemplate;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userMapper, tokenMapper, jdbcTemplate);
    }

    @Test
    @DisplayName("首个账号注册成功：密码加密存储，不授予管理员，且进入待审核状态")
    void firstRegisterIsNotAdminAndPending() {
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(userMapper.insert(any(AppUser.class))).thenAnswer(invocation -> {
            AppUser user = invocation.getArgument(0);
            user.setId(1L);
            return 1;
        });

        UserDto response = authService.register("alice", "secret123", "小 A", "  备考研究生，想记录学习进度  ");

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.displayName()).isEqualTo("小 A");
        assertThat(response.isAdmin()).isFalse();

        ArgumentCaptor<AppUser> userCaptor = ArgumentCaptor.forClass(AppUser.class);
        verify(userMapper).insert(userCaptor.capture());
        assertThat(userCaptor.getValue().getPasswordHash()).isNotEqualTo("secret123");
        assertThat(new BCryptPasswordEncoder().matches("secret123", userCaptor.getValue().getPasswordHash())).isTrue();
        assertThat(userCaptor.getValue().getIsAdmin()).isFalse();
        assertThat(userCaptor.getValue().getApplyNote()).isEqualTo("备考研究生，想记录学习进度");
        assertThat(userCaptor.getValue().getReviewStatus()).isEqualTo(ReviewStatus.PENDING);

        // 待审核账号不签发 Token，必须等管理员通过后登录
        verify(tokenMapper, never()).insert(any(AuthToken.class));
    }

    @Test
    @DisplayName("不填申请说明也能注册，申请说明保存为空")
    void registerWithoutApplyNote() {
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(userMapper.insert(any(AppUser.class))).thenAnswer(invocation -> {
            AppUser user = invocation.getArgument(0);
            user.setId(2L);
            return 1;
        });

        authService.register("bob", "secret123", null, "   ");

        ArgumentCaptor<AppUser> userCaptor = ArgumentCaptor.forClass(AppUser.class);
        verify(userMapper).insert(userCaptor.capture());
        assertThat(userCaptor.getValue().getApplyNote()).isNull();
        assertThat(userCaptor.getValue().getReviewStatus()).isEqualTo(ReviewStatus.PENDING);
    }

    @Test
    @DisplayName("申请说明超过 200 字时拒绝注册")
    void registerRejectsTooLongApplyNote() {
        String note = "学".repeat(201);

        assertThatThrownBy(() -> authService.register("alice", "secret123", null, note))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("申请说明不能超过 200");
        verify(userMapper, never()).insert(any(AppUser.class));
    }

    @Test
    @DisplayName("用户名已存在时返回统一失败文案，不暴露该用户名是否已存在")
    void registerRejectsDuplicateUsernameWithGenericMessage() {
        when(userMapper.selectCount(any())).thenReturn(1L);

        assertThatThrownBy(() -> authService.register("alice", "secret123", null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("注册失败，请更换用户名或稍后重试");
        verify(userMapper, never()).insert(any(AppUser.class));
    }

    @Test
    @DisplayName("用户名或密码格式不合规时拒绝注册")
    void registerValidatesCredentials() {
        assertThatThrownBy(() -> authService.register("a", "secret123", null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("用户名需为");
        assertThatThrownBy(() -> authService.register("alice", "123", null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("8-64");
        assertThatThrownBy(() -> authService.register("alice", "abcdefgh", null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("字母和数字");
    }

    @Test
    @DisplayName("登录成功签发 Token")
    void loginIssuesToken() {
        AppUser user = new AppUser();
        user.setId(2L);
        user.setUsername("alice");
        user.setDisplayName("Alice");
        user.setPasswordHash(new BCryptPasswordEncoder().encode("secret123"));
        user.setReviewStatus(ReviewStatus.APPROVED);
        when(userMapper.selectOne(any())).thenReturn(user);

        AuthResponse response = authService.login("alice", "secret123");

        assertThat(response.token()).isNotBlank();
        assertThat(response.user().username()).isEqualTo("alice");
        verify(tokenMapper).insert(any(AuthToken.class));
    }

    @Test
    @DisplayName("密码错误时拒绝登录且不签发 Token")
    void loginRejectsWrongPassword() {
        AppUser user = new AppUser();
        user.setId(2L);
        user.setUsername("alice");
        user.setPasswordHash(new BCryptPasswordEncoder().encode("secret123"));
        when(userMapper.selectOne(any())).thenReturn(user);

        assertThatThrownBy(() -> authService.login("alice", "wrong-pass"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("用户名或密码不正确");
        verify(tokenMapper, never()).insert(any(AuthToken.class));
    }

    @Test
    @DisplayName("有效 Token 解析出用户 id，空 Token 直接判未登录")
    void resolveTokenChecksValidity() {
        AuthToken token = new AuthToken();
        token.setUserId(9L);
        AppUser user = new AppUser();
        user.setId(9L);
        user.setDisabled(false);
        when(tokenMapper.selectOne(any())).thenReturn(token);
        when(userMapper.selectById(9L)).thenReturn(user);

        assertThat(authService.resolveToken("raw-token")).isEqualTo(9L);
        assertThat(authService.resolveToken("  ")).isNull();
    }

    @Test
    @DisplayName("账号被停用后，已签发的 Token 立即失效")
    void disabledUserTokenIsRejected() {
        AuthToken token = new AuthToken();
        token.setUserId(9L);
        AppUser user = new AppUser();
        user.setId(9L);
        user.setDisabled(true);
        when(tokenMapper.selectOne(any())).thenReturn(token);
        when(userMapper.selectById(9L)).thenReturn(user);

        assertThat(authService.resolveToken("raw-token")).isNull();
    }

    @Test
    @DisplayName("待审核账号登录被拒绝并提示正在审核中")
    void pendingUserCannotLogin() {
        AppUser user = new AppUser();
        user.setId(2L);
        user.setUsername("alice");
        user.setPasswordHash(new BCryptPasswordEncoder().encode("secret123"));
        user.setReviewStatus(ReviewStatus.PENDING);
        when(userMapper.selectOne(any())).thenReturn(user);

        assertThatThrownBy(() -> authService.login("alice", "secret123"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("账号正在审核中，请等待管理员通过后再登录");
        verify(tokenMapper, never()).insert(any(AuthToken.class));
    }

    @Test
    @DisplayName("审核被拒绝的账号登录时提示原因")
    void rejectedUserCannotLoginWithReason() {
        AppUser user = new AppUser();
        user.setId(2L);
        user.setUsername("alice");
        user.setPasswordHash(new BCryptPasswordEncoder().encode("secret123"));
        user.setReviewStatus(ReviewStatus.REJECTED);
        user.setReviewNote("资料不完整");
        when(userMapper.selectOne(any())).thenReturn(user);

        assertThatThrownBy(() -> authService.login("alice", "secret123"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("注册申请未通过审核：资料不完整，请联系管理员");
        verify(tokenMapper, never()).insert(any(AuthToken.class));
    }

    @Test
    @DisplayName("拒绝时未填理由，登录提示不包含原因")
    void rejectedUserWithoutReasonCannotLogin() {
        AppUser user = new AppUser();
        user.setId(2L);
        user.setUsername("alice");
        user.setPasswordHash(new BCryptPasswordEncoder().encode("secret123"));
        user.setReviewStatus(ReviewStatus.REJECTED);
        when(userMapper.selectOne(any())).thenReturn(user);

        assertThatThrownBy(() -> authService.login("alice", "secret123"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("注册申请未通过审核，请联系管理员");
        verify(tokenMapper, never()).insert(any(AuthToken.class));
    }

    @Test
    @DisplayName("待审核或被拒绝账号的历史 Token 一律失效")
    void pendingOrRejectedTokenIsRejected() {
        AuthToken token = new AuthToken();
        token.setUserId(9L);
        AppUser user = new AppUser();
        user.setId(9L);
        user.setDisabled(false);
        user.setReviewStatus(ReviewStatus.PENDING);
        when(tokenMapper.selectOne(any())).thenReturn(token);
        when(userMapper.selectById(9L)).thenReturn(user);

        assertThat(authService.resolveToken("raw-token")).isNull();

        user.setReviewStatus(ReviewStatus.REJECTED);
        assertThat(authService.resolveToken("raw-token")).isNull();
    }

    @Test
    @DisplayName("停用账号即使密码正确也拒绝登录")
    void disabledUserCannotLogin() {
        AppUser user = new AppUser();
        user.setId(2L);
        user.setUsername("alice");
        user.setDisabled(true);
        user.setPasswordHash(new BCryptPasswordEncoder().encode("secret123"));
        when(userMapper.selectOne(any())).thenReturn(user);

        assertThatThrownBy(() -> authService.login("alice", "secret123"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("账号已被停用，请联系管理员");
        verify(tokenMapper, never()).insert(any(AuthToken.class));
    }

    @Test
    @DisplayName("退出登录作废该账号全部 Token")
    void logoutAllDeletesAllTokensOfUser() {
        authService.logoutAll(9L);
        verify(tokenMapper).delete(any());
    }
}
