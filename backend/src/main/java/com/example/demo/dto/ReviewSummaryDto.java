package com.example.demo.dto;

import java.time.LocalDate;

/**
 * 复盘页顶部的自动摘要（只读）。
 * studyMinutes 只统计学习类任务（type=STUDY，空值按 STUDY），与指标页口径一致。
 */
public record ReviewSummaryDto(
        String type,
        LocalDate periodStart,
        LocalDate periodEnd,
        int plannedTasks,
        int completedTasks,
        int studyMinutes,
        int habitDone,
        int habitExpected,
        int overdueTasks,
        int cancelledTasks
) {
}
