package com.example.demo.service;

import com.example.demo.entity.Task;

import java.time.LocalDate;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/**
 * 学习数据口径的公共计算：只统计学习类任务（type=STUDY，空值按 STUDY），
 * 实际时长取 actualMinutes，连续天数按 completedAt 的日期去重后向前数。
 */
public final class LearningStats {

    private LearningStats() {
    }

    public static boolean isStudyTask(Task task) {
        return task.getType() == null || "STUDY".equals(task.getType());
    }

    public static int actualMinutes(Task task) {
        return task.getActualMinutes() == null ? 0 : task.getActualMinutes();
    }

    public static int studyMinutes(Task task) {
        return isStudyTask(task) ? actualMinutes(task) : 0;
    }

    public static boolean isCompleted(Task task) {
        return "DONE".equals(task.getStatus()) && task.getCompletedAt() != null;
    }

    public static Set<LocalDate> studyDays(Collection<Task> tasks) {
        Set<LocalDate> days = new HashSet<>();
        for (Task task : tasks) {
            if (isCompleted(task) && isStudyTask(task)) {
                days.add(task.getCompletedAt().toLocalDate());
            }
        }
        return days;
    }

    /**
     * 连续学习天数：今天有记录则从今天往前数；今天还没记录时保留到昨天，避免一天未开始就清零。
     */
    public static int streakDays(Collection<Task> tasks) {
        Set<LocalDate> days = studyDays(tasks);
        if (days.isEmpty()) {
            return 0;
        }
        LocalDate cursor = LocalDate.now();
        if (!days.contains(cursor)) {
            cursor = cursor.minusDays(1);
        }
        int streak = 0;
        while (days.contains(cursor)) {
            streak++;
            cursor = cursor.minusDays(1);
        }
        return streak;
    }
}
