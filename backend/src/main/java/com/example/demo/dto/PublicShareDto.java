package com.example.demo.dto;

import java.time.LocalDateTime;

/**
 * 公开分享页数据：只包含这一条分享的快照内容，不含账号、Token 之外的其他信息。
 */
public record PublicShareDto(
        String type,
        String title,
        String subject,
        int durationMinutes,
        String shareDate,
        Integer dayNumber,
        Integer completedTasks,
        int streakDays,
        LocalDateTime createdAt
) {
}
