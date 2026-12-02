package com.example.demo.dto;

import java.time.LocalDateTime;

/**
 * 登录用户自己的分享记录，包含随机 token 与开关状态。
 */
public record ShareLinkDto(
        Long id,
        String token,
        String type,
        String title,
        String subject,
        int durationMinutes,
        String shareDate,
        Integer dayNumber,
        Integer completedTasks,
        int streakDays,
        boolean active,
        LocalDateTime createdAt
) {
}
