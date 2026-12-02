package com.example.demo.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.demo.common.PasswordPolicy;
import com.example.demo.common.BusinessException;
import com.example.demo.common.ErrorCode;
import com.example.demo.common.ReviewStatus;
import com.example.demo.dto.AdminAuditLogDto;
import com.example.demo.dto.AdminUserDto;
import com.example.demo.dto.PageResult;
import com.example.demo.entity.AdminAuditLog;
import com.example.demo.entity.AppUser;
import com.example.demo.entity.AuthToken;
import com.example.demo.mapper.AdminAuditLogMapper;
import com.example.demo.mapper.AppUserMapper;
import com.example.demo.mapper.AuthTokenMapper;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 后台账号管理：注册审核、用户列表、重置密码、启用 / 停用账号，并记录管理员操作审计日志。
 * 停用策略：只标记账号停用并作废其全部 Token，业务数据完整保留，可随时重新启用；
 * 同时禁止停用自己、禁止停用最后一个管理员，保证系统始终有管理员可用。
 */
@Service
public class AdminService {

    private static final int AUDIT_LOG_MAX_LIMIT = 200;
    private static final int REVIEW_NOTE_MAX_LENGTH = 200;
    private static final int MAX_PAGE_SIZE = 50;
    private static final int MAX_PAGE = 10000;

    private final AppUserMapper userMapper;
    private final AuthTokenMapper tokenMapper;
    private final AdminAuditLogMapper auditLogMapper;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public AdminService(AppUserMapper userMapper, AuthTokenMapper tokenMapper,
                        AdminAuditLogMapper auditLogMapper) {
        this.userMapper = userMapper;
        this.tokenMapper = tokenMapper;
        this.auditLogMapper = auditLogMapper;
    }

    /**
     * 账号列表分页：按 id 升序稳定排序，返回 {@link PageResult}。
     */
    public PageResult<AdminUserDto> listUsers(int page, int size) {
        int pageNo = normalizePage(page);
        int pageSize = normalizeSize(size);
        Long count = userMapper.selectCount(Wrappers.lambdaQuery(AppUser.class));
        long total = count == null ? 0 : count;
        if (total == 0) {
            return PageResult.of(List.of(), pageNo, pageSize, 0);
        }
        int offset = (pageNo - 1) * pageSize;
        List<AdminUserDto> users = userMapper.selectList(Wrappers.lambdaQuery(AppUser.class)
                        .orderByAsc(AppUser::getId)
                        .last("LIMIT " + pageSize + " OFFSET " + offset))
                .stream()
                .map(this::toAdminDto)
                .toList();
        return PageResult.of(users, pageNo, pageSize, total);
    }

    /**
     * 待审核注册申请分页，按注册时间从早到晚排列，方便先来先审。
     */
    public PageResult<AdminUserDto> listPendingUsers(int page, int size) {
        int pageNo = normalizePage(page);
        int pageSize = normalizeSize(size);
        Long count = userMapper.selectCount(Wrappers.lambdaQuery(AppUser.class)
                .eq(AppUser::getReviewStatus, ReviewStatus.PENDING));
        long total = count == null ? 0 : count;
        if (total == 0) {
            return PageResult.of(List.of(), pageNo, pageSize, 0);
        }
        int offset = (pageNo - 1) * pageSize;
        List<AdminUserDto> users = userMapper.selectList(Wrappers.lambdaQuery(AppUser.class)
                        .eq(AppUser::getReviewStatus, ReviewStatus.PENDING)
                        .orderByAsc(AppUser::getCreatedAt)
                        .orderByAsc(AppUser::getId)
                        .last("LIMIT " + pageSize + " OFFSET " + offset))
                .stream()
                .map(this::toAdminDto)
                .toList();
        return PageResult.of(users, pageNo, pageSize, total);
    }

    public List<AdminAuditLogDto> listAuditLogs(int limit) {
        int size = Math.max(1, Math.min(limit, AUDIT_LOG_MAX_LIMIT));
        return auditLogMapper.selectList(Wrappers.lambdaQuery(AdminAuditLog.class)
                        .orderByDesc(AdminAuditLog::getId)
                        .last("LIMIT " + size))
                .stream()
                .map(log -> new AdminAuditLogDto(log.getId(), log.getOperatorUsername(), log.getAction(),
                        log.getTargetUsername(), log.getDetail(), log.getCreatedAt()))
                .toList();
    }

    /**
     * 审核注册申请：通过后账号才能登录；拒绝理由选填，不填也可直接拒绝。
     * 只允许审核待审核账号，已有账号和管理员不会被误操作锁在外面。
     */
    @Transactional
    public void reviewUser(Long operatorId, Long targetId, boolean approved, String reason) {
        AppUser target = userMapper.selectById(targetId);
        if (target == null) {
            throw new BusinessException(ErrorCode.ACCOUNT_NOT_FOUND, "账号不存在");
        }
        if (Boolean.TRUE.equals(target.getIsAdmin())) {
            throw new BusinessException(ErrorCode.ADMIN_REVIEW_NOT_REQUIRED, "管理员账号无需审核");
        }
        if (!ReviewStatus.PENDING.equals(target.getReviewStatus())) {
            throw new BusinessException(ErrorCode.NOT_PENDING_REVIEW, "该账号当前不是待审核状态");
        }
        String note = StringUtils.hasText(reason) ? reason.trim() : null;
        if (note != null && note.length() > REVIEW_NOTE_MAX_LENGTH) {
            throw new BusinessException(ErrorCode.TEXT_TOO_LONG,
                    "拒绝原因不能超过 " + REVIEW_NOTE_MAX_LENGTH + " 个字符");
        }
        target.setReviewStatus(approved ? ReviewStatus.APPROVED : ReviewStatus.REJECTED);
        target.setReviewNote(approved ? null : note);
        target.setReviewedAt(LocalDateTime.now());
        userMapper.updateById(target);
        if (!approved) {
            // 兜底：拒绝后该账号任何已存在的 Token 都不能再使用
            tokenMapper.delete(Wrappers.lambdaQuery(AuthToken.class).eq(AuthToken::getUserId, targetId));
        }
        String detail = approved
                ? "通过了注册申请"
                : (note == null ? "拒绝了注册申请（未填写理由）" : "拒绝了注册申请：" + note);
        recordAudit(operatorId, approved ? "APPROVE_USER" : "REJECT_USER", target, detail);
    }

    /**
     * 管理员重置指定账号的密码（也可以重置自己），并作废该账号已有 Token。
     */
    @Transactional
    public void resetPassword(Long operatorId, Long targetId, String newPassword) {
        PasswordPolicy.validate(newPassword);
        AppUser user = userMapper.selectById(targetId);
        if (user == null) {
            throw new BusinessException(ErrorCode.ACCOUNT_NOT_FOUND, "账号不存在");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword.trim()));
        userMapper.updateById(user);
        tokenMapper.delete(Wrappers.lambdaQuery(AuthToken.class).eq(AuthToken::getUserId, targetId));
        recordAudit(operatorId, "RESET_PASSWORD", user, "重置了该账号的密码");
    }

    /**
     * 启用 / 停用账号：停用后不能登录，已签发 Token 立即失效，业务数据保留。
     */
    @Transactional
    public void setDisabled(Long operatorId, Long targetId, boolean disabled) {
        if (disabled && Objects.equals(operatorId, targetId)) {
            throw new BusinessException(ErrorCode.CANNOT_DISABLE_SELF, "不能停用当前登录账号");
        }
        AppUser target = userMapper.selectById(targetId);
        if (target == null) {
            throw new BusinessException(ErrorCode.ACCOUNT_NOT_FOUND, "账号不存在");
        }
        if (disabled && Boolean.TRUE.equals(target.getIsAdmin())) {
            Long adminCount = userMapper.selectCount(
                    Wrappers.lambdaQuery(AppUser.class).eq(AppUser::getIsAdmin, true));
            if (adminCount != null && adminCount <= 1) {
                throw new BusinessException(ErrorCode.LAST_ADMIN, "不能停用最后一个管理员");
            }
        }
        target.setDisabled(disabled);
        userMapper.updateById(target);
        if (disabled) {
            tokenMapper.delete(Wrappers.lambdaQuery(AuthToken.class).eq(AuthToken::getUserId, targetId));
        }
        recordAudit(operatorId, disabled ? "DISABLE_USER" : "ENABLE_USER", target,
                disabled ? "停用了该账号" : "启用了该账号");
    }

    private int normalizePage(int page) {
        if (page > MAX_PAGE) {
            throw new BusinessException(ErrorCode.PAGE_TOO_LARGE, "页码过大");
        }
        return Math.max(page, 1);
    }

    private int normalizeSize(int size) {
        return Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
    }

    private AdminUserDto toAdminDto(AppUser user) {
        return new AdminUserDto(user.getId(), user.getUsername(), user.getDisplayName(),
                Boolean.TRUE.equals(user.getIsAdmin()), Boolean.TRUE.equals(user.getDisabled()),
                user.getCreatedAt(), user.getApplyNote(), user.getReviewStatus(),
                user.getReviewNote(), user.getReviewedAt());
    }

    private void recordAudit(Long operatorId, String action, AppUser target, String detail) {
        AppUser operator = operatorId == null ? null : userMapper.selectById(operatorId);
        AdminAuditLog log = new AdminAuditLog();
        log.setOperatorId(operatorId);
        log.setOperatorUsername(operator == null ? "unknown" : operator.getUsername());
        log.setAction(action);
        log.setTargetId(target.getId());
        log.setTargetUsername(target.getUsername());
        log.setDetail(detail);
        log.setCreatedAt(LocalDateTime.now());
        auditLogMapper.insert(log);
    }
}
