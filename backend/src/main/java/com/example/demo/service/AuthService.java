package com.example.demo.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.demo.common.BusinessException;
import com.example.demo.common.ErrorCode;
import com.example.demo.common.PasswordPolicy;
import com.example.demo.common.ReviewStatus;
import com.example.demo.dto.AuthResponse;
import com.example.demo.dto.UserDto;
import com.example.demo.entity.AppUser;
import com.example.demo.entity.AuthToken;
import com.example.demo.mapper.AppUserMapper;
import com.example.demo.mapper.AuthTokenMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 注册、登录与 Token 校验。
 * 密码使用 BCrypt 哈希；Token 为随机串，数据库只保存其 SHA-256 摘要，默认 7 天有效。
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private static final Duration TOKEN_TTL = Duration.ofDays(7);
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9_]{3,32}$");
    private static final String DUPLICATE_REGISTER_MESSAGE = "注册失败，请更换用户名或稍后重试";
    private static final int APPLY_NOTE_MAX_LENGTH = 200;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final List<String> LEGACY_TABLES = List.of(
            "plan", "task", "habit", "habit_log", "resource", "review");

    private final AppUserMapper userMapper;
    private final AuthTokenMapper tokenMapper;
    private final JdbcTemplate jdbcTemplate;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public AuthService(AppUserMapper userMapper, AuthTokenMapper tokenMapper, JdbcTemplate jdbcTemplate) {
        this.userMapper = userMapper;
        this.tokenMapper = tokenMapper;
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * 注册：账号默认为待审核状态，不签发 Token，需管理员通过后才能登录。
     * applyNote 为用户填写的申请说明，选填，管理员审批时可见。
     */
    public UserDto register(String username, String password, String displayName, String applyNote) {
        String name = normalizeUsername(username);
        PasswordPolicy.validate(password);
        String nickname = StringUtils.hasText(displayName) ? displayName.trim() : name;
        if (nickname.length() > 50) {
            throw new BusinessException(ErrorCode.TEXT_TOO_LONG, "昵称不能超过 50 个字符");
        }
        String note = StringUtils.hasText(applyNote) ? applyNote.trim() : null;
        if (note != null && note.length() > APPLY_NOTE_MAX_LENGTH) {
            throw new BusinessException(ErrorCode.TEXT_TOO_LONG, "申请说明不能超过 " + APPLY_NOTE_MAX_LENGTH + " 个字符");
        }
        // 先做一次费时的 BCrypt，再查重：减少“用户名是否存在”的响应时间差异；重复时也统一文案，避免账号枚举
        String passwordHash = passwordEncoder.encode(password.trim());
        if (userMapper.selectCount(Wrappers.lambdaQuery(AppUser.class).eq(AppUser::getUsername, name)) > 0) {
            throw new BusinessException(ErrorCode.DUPLICATE_USERNAME, DUPLICATE_REGISTER_MESSAGE);
        }

        boolean firstAccount = userMapper.selectCount(null) == 0;
        AppUser user = new AppUser();
        user.setUsername(name);
        user.setPasswordHash(passwordHash);
        user.setDisplayName(nickname);
        // 注册不再授予管理员：管理员只由启动时的环境变量引导，避免“先到先得”和并发竞态
        user.setIsAdmin(false);
        // 新注册账号必须经过管理员审核才能登录
        user.setApplyNote(note);
        user.setReviewStatus(ReviewStatus.PENDING);
        user.setCreatedAt(LocalDateTime.now());
        try {
            userMapper.insert(user);
        } catch (DuplicateKeyException e) {
            // 并发注册同名账号：唯一索引兜底，仍返回统一文案
            throw new BusinessException(ErrorCode.DUPLICATE_USERNAME, DUPLICATE_REGISTER_MESSAGE);
        }

        // 升级前的历史数据（user_id 为 NULL）归属到第一个账号；只是数据归属，不带任何权限
        if (firstAccount) {
            claimLegacyData(user.getId());
        }
        return toDto(user);
    }

    public AuthResponse login(String username, String password) {
        String name = normalizeUsername(username);
        if (!StringUtils.hasText(password)) {
            throw new BusinessException(ErrorCode.BAD_CREDENTIALS, "请输入密码");
        }
        AppUser user = userMapper.selectOne(Wrappers.lambdaQuery(AppUser.class)
                .eq(AppUser::getUsername, name)
                .last("LIMIT 1"));
        if (user == null || !passwordEncoder.matches(password.trim(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.BAD_CREDENTIALS, "用户名或密码不正确");
        }
        if (Boolean.TRUE.equals(user.getDisabled())) {
            throw new BusinessException(ErrorCode.ACCOUNT_DISABLED, "账号已被停用，请联系管理员");
        }
        if (ReviewStatus.PENDING.equals(user.getReviewStatus())) {
            throw new BusinessException(ErrorCode.ACCOUNT_PENDING, "账号正在审核中，请等待管理员通过后再登录");
        }
        if (ReviewStatus.REJECTED.equals(user.getReviewStatus())) {
            String reason = StringUtils.hasText(user.getReviewNote())
                    ? "：" + user.getReviewNote()
                    : "";
            throw new BusinessException(ErrorCode.ACCOUNT_REJECTED, "注册申请未通过审核" + reason + "，请联系管理员");
        }
        return issueToken(user);
    }

    /**
     * 校验 Token，返回用户 id；无效或过期返回 null。
     */
    public Long resolveToken(String token) {
        if (!StringUtils.hasText(token)) {
            return null;
        }
        AuthToken stored = tokenMapper.selectOne(Wrappers.lambdaQuery(AuthToken.class)
                .eq(AuthToken::getTokenHash, sha256(token.trim()))
                .gt(AuthToken::getExpiresAt, LocalDateTime.now())
                .last("LIMIT 1"));
        if (stored == null) {
            return null;
        }
        // 账号被停用或未通过审核后，已签发的 Token 立即视为无效
        AppUser user = userMapper.selectById(stored.getUserId());
        if (user == null || Boolean.TRUE.equals(user.getDisabled())) {
            return null;
        }
        if (ReviewStatus.PENDING.equals(user.getReviewStatus())
                || ReviewStatus.REJECTED.equals(user.getReviewStatus())) {
            return null;
        }
        return stored.getUserId();
    }

    public UserDto me(Long userId) {
        AppUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.ACCOUNT_NOT_FOUND, "账号不存在");
        }
        return toDto(user);
    }

    public void logoutAll(Long userId) {
        if (userId == null) {
            return;
        }
        // 退出登录作废该账号全部 Token（含其他设备）
        tokenMapper.delete(Wrappers.lambdaQuery(AuthToken.class).eq(AuthToken::getUserId, userId));
    }

    /**
     * 修改自己的密码：校验旧密码，成功后作废该账号全部 Token，需要重新登录。
     */
    public void changePassword(Long userId, String currentPassword, String newPassword) {
        if (!StringUtils.hasText(currentPassword)) {
            throw new BusinessException(ErrorCode.CURRENT_PASSWORD_INVALID, "请输入当前密码");
        }
        AppUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.ACCOUNT_NOT_FOUND, "账号不存在");
        }
        if (!passwordEncoder.matches(currentPassword.trim(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.CURRENT_PASSWORD_INVALID, "当前密码不正确");
        }
        PasswordPolicy.validate(newPassword);
        user.setPasswordHash(passwordEncoder.encode(newPassword.trim()));
        userMapper.updateById(user);
        tokenMapper.delete(Wrappers.lambdaQuery(AuthToken.class).eq(AuthToken::getUserId, userId));
    }

    private AuthResponse issueToken(AppUser user) {
        byte[] raw = new byte[32];
        RANDOM.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);

        LocalDateTime now = LocalDateTime.now();
        AuthToken record = new AuthToken();
        record.setTokenHash(sha256(token));
        record.setUserId(user.getId());
        record.setCreatedAt(now);
        record.setExpiresAt(now.plus(TOKEN_TTL));
        tokenMapper.insert(record);

        return new AuthResponse(token, toDto(user));
    }

    private void claimLegacyData(Long userId) {
        for (String table : LEGACY_TABLES) {
            try {
                int claimed = jdbcTemplate.update("UPDATE " + table + " SET user_id = ? WHERE user_id IS NULL", userId);
                if (claimed > 0) {
                    log.info("历史数据归属到首个账号：表 {} 迁移 {} 行", table, claimed);
                }
            } catch (RuntimeException e) {
                log.warn("历史数据迁移失败：表 {}，{}", table, e.getMessage());
            }
        }
    }

    private String normalizeUsername(String username) {
        String name = username == null ? "" : username.trim();
        if (!USERNAME_PATTERN.matcher(name).matches()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "用户名需为 3-32 位字母、数字或下划线");
        }
        return name;
    }

    private UserDto toDto(AppUser user) {
        return new UserDto(user.getId(), user.getUsername(), user.getDisplayName(),
                Boolean.TRUE.equals(user.getIsAdmin()));
    }

    private String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder builder = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                builder.append(String.format("%02x", b));
            }
            return builder.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("当前 JDK 不支持 SHA-256", e);
        }
    }
}
