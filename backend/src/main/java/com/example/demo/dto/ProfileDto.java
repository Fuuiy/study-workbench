package com.example.demo.dto;

import java.time.LocalDateTime;

/**
 * 个人资料页：账号信息 + 累计学习数据。
 * 学习时长只统计学习类任务（type=STUDY，空值按 STUDY）的已补录实际时长；
 * 连续学习天数按「有 completed_at 的学习类任务日期」连续计算。
 */
public record ProfileDto(
        Long id,
        String username,
        String displayName,
        Boolean isAdmin,
        LocalDateTime createdAt,
        int totalStudyMinutes,
        int completedTasks,
        int streakDays
) {
}
