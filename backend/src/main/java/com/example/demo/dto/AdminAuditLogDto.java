package com.example.demo.dto;

import java.time.LocalDateTime;

/**
 * 后台审计日志列表项。
 */
public record AdminAuditLogDto(Long id, String operatorUsername, String action,
                               String targetUsername, String detail, LocalDateTime createdAt) {
}
