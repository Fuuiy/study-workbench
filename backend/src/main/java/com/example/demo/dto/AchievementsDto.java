package com.example.demo.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 学习成果页：正在学习的技能、近 6 个月趋势、本月习惯坚持情况，
 * 以及按「月份 → 学科」归档的已完成任务。
 */
public record AchievementsDto(
        int totalCompletedTasks,
        int totalStudyMinutes,
        int streakDays,
        int currentMonthCompleted,
        int currentMonthStudyMinutes,
        List<SkillSummary> skills,
        List<TrendPoint> trend,
        MonthHabit habit,
        List<MonthArchive> months
) {

    public record SkillSummary(
            Long planId,
            String title,
            String subject,
            int progress,
            String startDate,
            String targetDate,
            int studyMinutes,
            int dayNumber
    ) {
    }

    public record TrendPoint(String month, String label, int minutes, int completedTasks) {
    }

    public record MonthHabit(
            String label,
            int done,
            int expected,
            double adherenceRate,
            List<HabitStat> habits
    ) {
    }

    public record HabitStat(
            Long id,
            String name,
            String color,
            String icon,
            int done,
            int expected,
            double adherenceRate
    ) {
    }

    public record MonthArchive(
            String month,
            String label,
            int completedTasks,
            int studyMinutes,
            List<SubjectGroup> subjects
    ) {
    }

    public record SubjectGroup(
            String subject,
            int completedTasks,
            int studyMinutes,
            List<Item> items
    ) {
    }

    public record Item(
            Long id,
            String name,
            String type,
            String subject,
            Integer actualMinutes,
            LocalDateTime completedAt
    ) {
    }
}
