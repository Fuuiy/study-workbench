package com.example.demo.dto;

import java.time.LocalDateTime;

/**
 * 后台管理页的用户列表项，包含注册申请说明、审核状态与拒绝原因。
 */
public record AdminUserDto(Long id, String username, String displayName,
                           Boolean isAdmin, Boolean disabled, LocalDateTime createdAt,
                           String applyNote, String reviewStatus, String reviewNote,
                           LocalDateTime reviewedAt) {
}
