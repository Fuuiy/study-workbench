package com.example.demo.dto;

import java.util.List;

/**
 * 指标口径（与产品调研文档、README 一致）：
 * - 今日/本周学习时长：学习类任务（type=STUDY，空值按 STUDY）已完成任务的 actualMinutes，按 completedAt 归集；上周同比在上周为 0 时返回 null
 * - 承诺完成率：分母 = 本周一至今天已到期且未取消的任务（未到期不进分母），分子 = 其中已完成
 * - 计划执行率：分母 = plannedDate 落在本周且未取消的任务，分子 = 其中已完成
 * - 时长完成率：本周计划任务的 actualMinutes 合计 / estimatedMinutes 合计
 * - 估时偏差：本周完成任务的 actualMinutes 合计 / estimatedMinutes 合计（&gt;1 表示低估）
 * - 习惯坚持率：完成次数 / 应完成次数（SKIPPED 不计入分母）
 */
public record MetricsDto(
        int todayStudyMinutes,
        int weekStudyMinutes,
        Double weekChangePercent,
        double commitmentCompletionRate,
        int dueCount,
        int dueDoneCount,
        double planExecutionRate,
        int plannedTaskCount,
        int plannedDoneCount,
        double durationCompletionRate,
        double estimationDeviation,
        double habitAdherenceRate,
        int habitDone,
        int habitExpected,
        int overdueTasks,
        int activeTasks,
        int postponedTotal,
        List<DailyMinutes> weekly
) {

    public record DailyMinutes(String date, String label, int minutes) {
    }
}
