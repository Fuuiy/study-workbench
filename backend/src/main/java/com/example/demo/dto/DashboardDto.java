package com.example.demo.dto;

import com.example.demo.entity.Plan;
import com.example.demo.entity.Review;
import com.example.demo.entity.Task;

import java.util.List;

/**
 * 总览看板数据：今日计划、逾期、本周目标、进行中、最近复盘、今日习惯、核心指标。
 */
public record DashboardDto(
        List<Task> todayTasks,
        List<Task> overdueTasks,
        List<Plan> weekPlans,
        List<Task> inProgress,
        Review latestReview,
        List<HabitDto> habits,
        MetricsDto metrics
) {
}
