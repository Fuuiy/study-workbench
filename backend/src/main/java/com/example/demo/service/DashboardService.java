package com.example.demo.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.demo.common.UserContext;
import com.example.demo.dto.DashboardDto;
import com.example.demo.dto.MetricsDto;
import com.example.demo.entity.Plan;
import com.example.demo.entity.Review;
import com.example.demo.entity.Task;
import com.example.demo.mapper.PlanMapper;
import com.example.demo.mapper.ReviewMapper;
import com.example.demo.mapper.TaskMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 总览看板：今日任务、逾期任务、进行中改为带 LIMIT 的 SQL 查询，不再加载当前用户全部任务；
 * 指标由 {@link MetricsService} 以 SQL 聚合提供。
 */
@Service
public class DashboardService {

    private static final int TODAY_LIMIT = 10;
    private static final int OVERDUE_LIMIT = 5;
    private static final int IN_PROGRESS_LIMIT = 5;

    private final TaskMapper taskMapper;
    private final PlanMapper planMapper;
    private final ReviewMapper reviewMapper;
    private final MetricsService metricsService;
    private final HabitService habitService;

    public DashboardService(TaskMapper taskMapper,
                            PlanMapper planMapper,
                            ReviewMapper reviewMapper,
                            MetricsService metricsService,
                            HabitService habitService) {
        this.taskMapper = taskMapper;
        this.planMapper = planMapper;
        this.reviewMapper = reviewMapper;
        this.metricsService = metricsService;
        this.habitService = habitService;
    }

    public DashboardDto build() {
        Long userId = UserContext.getUserId();
        LocalDate today = LocalDate.now();
        MetricsDto metrics = metricsService.compute();

        List<Task> todayTasks = taskMapper.selectTodayTasks(userId, today, TODAY_LIMIT);
        List<Task> overdueTasks = taskMapper.selectOverdueTasks(userId, today, OVERDUE_LIMIT);
        List<Task> inProgress = taskMapper.selectInProgressTasks(userId, IN_PROGRESS_LIMIT);

        List<Plan> weekPlans = planMapper.selectList(Wrappers.lambdaQuery(Plan.class)
                        .eq(Plan::getUserId, userId)
                        .ne(Plan::getStatus, "DONE"))
                .stream()
                .sorted(Comparator
                        .comparing((Plan plan) -> plan.getTargetDate() == null ? LocalDate.MAX : plan.getTargetDate())
                        .thenComparing(Plan::getId))
                .limit(4)
                .collect(Collectors.toList());

        Review latestReview = reviewMapper.selectOne(Wrappers.lambdaQuery(Review.class)
                .eq(Review::getUserId, userId)
                .orderByDesc(Review::getPeriodStart)
                .orderByDesc(Review::getId)
                .last("LIMIT 1"));

        return new DashboardDto(todayTasks, overdueTasks, weekPlans, inProgress, latestReview,
                habitService.listActive(), metrics);
    }
}
