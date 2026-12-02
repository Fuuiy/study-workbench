package com.example.demo.service;

import com.example.demo.common.ReviewStatus;
import com.example.demo.dto.AdminUserDto;
import com.example.demo.dto.PageResult;
import com.example.demo.entity.AdminAuditLog;
import com.example.demo.entity.AppUser;
import com.example.demo.mapper.AdminAuditLogMapper;
import com.example.demo.mapper.AppUserMapper;
import com.example.demo.mapper.AuthTokenMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 后台管理规则：列表、重置密码、停用/启用、审计日志，以及“不能停用自己 / 最后一个管理员”的约束。
 */
@ExtendWith(MockitoExtension.class)
class AdminServiceTest {

    @Mock
    private AppUserMapper userMapper;

    @Mock
    private AuthTokenMapper tokenMapper;

    @Mock
    private AdminAuditLogMapper auditLogMapper;

    private AdminService adminService;

    @BeforeEach
    void setUp() {
        adminService = new AdminService(userMapper, tokenMapper, auditLogMapper);
    }

    @Test
    @DisplayName("用户列表返回管理员与停用状态，不包含密码")
    void listUsersMapsFlags() {
        when(userMapper.selectCount(any())).thenReturn(1L);
        when(userMapper.selectList(any())).thenReturn(List.of(user(1L, "owner", true, false)));

        PageResult<AdminUserDto> result = adminService.listUsers(1, 10);

        assertThat(result.items()).hasSize(1);
        assertThat(result.total()).isEqualTo(1);
        assertThat(result.hasMore()).isFalse();
        assertThat(result.items().get(0).isAdmin()).isTrue();
        assertThat(result.items().get(0).disabled()).isFalse();
    }

    @Test
    @DisplayName("账号列表分页参数归一化：page<1 归 1，size 上限 50")
    void listUsersNormalizesPaging() {
        when(userMapper.selectCount(any())).thenReturn(60L);
        when(userMapper.selectList(any())).thenReturn(List.of(user(51L, "member", false, false)));

        PageResult<AdminUserDto> result = adminService.listUsers(0, 999);

        assertThat(result.page()).isEqualTo(1);
        assertThat(result.size()).isEqualTo(50);
        assertThat(result.total()).isEqualTo(60);
        assertThat(result.hasMore()).isTrue();
    }

    @Test
    @DisplayName("待审核列表只返回 PENDING 账号，并带出注册申请说明")
    void listPendingUsersMapsReviewStatus() {
        AppUser pending = user(3L, "newbie", false, false);
        pending.setReviewStatus(ReviewStatus.PENDING);
        pending.setApplyNote("想用工作台规划考研复习");
        when(userMapper.selectCount(any())).thenReturn(1L);
        when(userMapper.selectList(any())).thenReturn(List.of(pending));

        PageResult<AdminUserDto> result = adminService.listPendingUsers(1, 10);

        assertThat(result.items()).hasSize(1);
        assertThat(result.total()).isEqualTo(1);
        assertThat(result.items().get(0).reviewStatus()).isEqualTo(ReviewStatus.PENDING);
        assertThat(result.items().get(0).applyNote()).isEqualTo("想用工作台规划考研复习");
    }

    @Test
    @DisplayName("通过注册申请：状态改为已通过并写入审计日志")
    void approvePendingUser() {
        AppUser target = user(2L, "newbie", false, false);
        target.setReviewStatus(ReviewStatus.PENDING);
        when(userMapper.selectById(2L)).thenReturn(target);

        adminService.reviewUser(1L, 2L, true, null);

        assertThat(target.getReviewStatus()).isEqualTo(ReviewStatus.APPROVED);
        assertThat(target.getReviewNote()).isNull();
        assertThat(target.getReviewedAt()).isNotNull();
        verify(userMapper).updateById(target);
        verify(tokenMapper, never()).delete(any());

        ArgumentCaptor<AdminAuditLog> audit = ArgumentCaptor.forClass(AdminAuditLog.class);
        verify(auditLogMapper).insert(audit.capture());
        assertThat(audit.getValue().getAction()).isEqualTo("APPROVE_USER");
        assertThat(audit.getValue().getTargetUsername()).isEqualTo("newbie");
    }

    @Test
    @DisplayName("拒绝注册申请理由选填：不填也能直接拒绝并写审计日志")
    void rejectWithoutReason() {
        AppUser target = user(2L, "newbie", false, false);
        target.setReviewStatus(ReviewStatus.PENDING);
        when(userMapper.selectById(2L)).thenReturn(target);

        adminService.reviewUser(1L, 2L, false, "   ");

        assertThat(target.getReviewStatus()).isEqualTo(ReviewStatus.REJECTED);
        assertThat(target.getReviewNote()).isNull();
        assertThat(target.getReviewedAt()).isNotNull();
        verify(userMapper).updateById(target);
        verify(tokenMapper).delete(any());

        ArgumentCaptor<AdminAuditLog> audit = ArgumentCaptor.forClass(AdminAuditLog.class);
        verify(auditLogMapper).insert(audit.capture());
        assertThat(audit.getValue().getAction()).isEqualTo("REJECT_USER");
        assertThat(audit.getValue().getDetail()).contains("未填写理由");
    }

    @Test
    @DisplayName("拒绝注册申请：记录原因、作废 Token 并写审计日志")
    void rejectPendingUser() {
        AppUser target = user(2L, "newbie", false, false);
        target.setReviewStatus(ReviewStatus.PENDING);
        when(userMapper.selectById(2L)).thenReturn(target);

        adminService.reviewUser(1L, 2L, false, "资料不完整");

        assertThat(target.getReviewStatus()).isEqualTo(ReviewStatus.REJECTED);
        assertThat(target.getReviewNote()).isEqualTo("资料不完整");
        verify(userMapper).updateById(target);
        verify(tokenMapper).delete(any());

        ArgumentCaptor<AdminAuditLog> audit = ArgumentCaptor.forClass(AdminAuditLog.class);
        verify(auditLogMapper).insert(audit.capture());
        assertThat(audit.getValue().getAction()).isEqualTo("REJECT_USER");
        assertThat(audit.getValue().getDetail()).contains("资料不完整");
    }

    @Test
    @DisplayName("已有账号（已通过）不能被再次审核锁在门外")
    void cannotReviewNonPendingUser() {
        when(userMapper.selectById(2L)).thenReturn(user(2L, "member", false, false));

        assertThatThrownBy(() -> adminService.reviewUser(1L, 2L, false, "任意原因"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("该账号当前不是待审核状态");
        verify(userMapper, never()).updateById(any(AppUser.class));
    }

    @Test
    @DisplayName("管理员账号无需审核，也不能被拒绝")
    void cannotReviewAdmin() {
        AppUser admin = user(1L, "owner", true, false);
        admin.setReviewStatus(ReviewStatus.PENDING);
        when(userMapper.selectById(1L)).thenReturn(admin);

        assertThatThrownBy(() -> adminService.reviewUser(9L, 1L, false, "任意原因"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("管理员账号无需审核");
    }

    @Test
    @DisplayName("重置密码：加密存储、作废对方 Token，并写入审计日志")
    void resetPasswordEncodesAndInvalidatesTokens() {
        when(userMapper.selectById(2L)).thenReturn(user(2L, "member", false, false));

        adminService.resetPassword(9L, 2L, "newpass123");

        ArgumentCaptor<AppUser> captor = ArgumentCaptor.forClass(AppUser.class);
        verify(userMapper).updateById(captor.capture());
        assertThat(new BCryptPasswordEncoder().matches("newpass123", captor.getValue().getPasswordHash())).isTrue();
        verify(tokenMapper).delete(any());

        ArgumentCaptor<AdminAuditLog> audit = ArgumentCaptor.forClass(AdminAuditLog.class);
        verify(auditLogMapper).insert(audit.capture());
        assertThat(audit.getValue().getAction()).isEqualTo("RESET_PASSWORD");
        assertThat(audit.getValue().getTargetUsername()).isEqualTo("member");
    }

    @Test
    @DisplayName("重置密码校验密码强度")
    void resetPasswordValidatesStrength() {
        assertThatThrownBy(() -> adminService.resetPassword(9L, 2L, "123"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("8-64");
        assertThatThrownBy(() -> adminService.resetPassword(9L, 2L, "abcdefgh"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("字母和数字");
    }

    @Test
    @DisplayName("不能停用当前登录账号")
    void cannotDisableSelf() {
        assertThatThrownBy(() -> adminService.setDisabled(1L, 1L, true))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("不能停用当前登录账号");
        verify(userMapper, never()).updateById(any(AppUser.class));
    }

    @Test
    @DisplayName("不能停用最后一个管理员")
    void cannotDisableLastAdmin() {
        when(userMapper.selectById(1L)).thenReturn(user(1L, "owner", true, false));
        when(userMapper.selectCount(any())).thenReturn(1L);

        assertThatThrownBy(() -> adminService.setDisabled(9L, 1L, true))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("不能停用最后一个管理员");
        verify(userMapper, never()).updateById(any(AppUser.class));
    }

    @Test
    @DisplayName("停用普通账号：标记停用、作废 Token、写审计日志，数据不删除")
    void disableNormalUserKeepsData() {
        AppUser target = user(2L, "member", false, false);
        when(userMapper.selectById(2L)).thenReturn(target);

        adminService.setDisabled(1L, 2L, true);

        assertThat(target.getDisabled()).isTrue();
        verify(userMapper).updateById(target);
        verify(tokenMapper).delete(any());

        ArgumentCaptor<AdminAuditLog> audit = ArgumentCaptor.forClass(AdminAuditLog.class);
        verify(auditLogMapper).insert(audit.capture());
        assertThat(audit.getValue().getAction()).isEqualTo("DISABLE_USER");
    }

    @Test
    @DisplayName("启用账号：清除停用标记，不删除任何数据")
    void enableUserClearsFlag() {
        AppUser target = user(2L, "member", false, true);
        when(userMapper.selectById(2L)).thenReturn(target);

        adminService.setDisabled(1L, 2L, false);

        assertThat(target.getDisabled()).isFalse();
        verify(userMapper).updateById(target);
        verify(tokenMapper, never()).delete(any());
    }

    private AppUser user(Long id, String username, boolean admin, boolean disabled) {
        AppUser user = new AppUser();
        user.setId(id);
        user.setUsername(username);
        user.setDisplayName(username);
        user.setIsAdmin(admin);
        user.setDisabled(disabled);
        user.setReviewStatus(ReviewStatus.APPROVED);
        return user;
    }
}
