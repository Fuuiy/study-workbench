package com.example.demo.service;

import com.example.demo.dto.DashboardDto;
import com.example.demo.dto.MetricsDto;
import com.example.demo.entity.Plan;
import com.example.demo.entity.Review;
import com.example.demo.entity.Task;
import com.example.demo.mapper.PlanMapper;
import com.example.demo.mapper.ReviewMapper;
import com.example.demo.mapper.TaskMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * 总览看板：三个任务列表由 SQL 排序并截断，服务层负责组装与最近复盘、本周目标。
 */
@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock
    private TaskMapper taskMapper;

    @Mock
    private PlanMapper planMapper;

    @Mock
    private ReviewMapper reviewMapper;

    @Mock
    private MetricsService metricsService;

    @Mock
    private HabitService habitService;

    @InjectMocks
    private DashboardService dashboardService;

    private LocalDate today;

    @BeforeEach
    void setUp() {
        today = LocalDate.now();
    }

    @Test
    @DisplayName("看板聚合：今日任务、逾期、进行中直接使用 SQL 分页结果，本周目标按截止日排序")
    void buildAggregatesDashboardSections() {
        Task focusToday = task(1L, "TODO", today, null, "LOW", true);
        Task highToday = task(2L, "TODO", today, null, "HIGH", false);
        Task doingToday = task(3L, "DOING", today, null, "MEDIUM", false);
        when(taskMapper.selectTodayTasks(any(), eq(today), eq(10)))
                .thenReturn(List.of(focusToday, highToday, doingToday));

        Task overdueNewer = task(11L, "TODO", null, today.minusDays(1), "MEDIUM", false);
        Task overdueOlder = task(10L, "TODO", null, today.minusDays(3), "MEDIUM", false);
        when(taskMapper.selectOverdueTasks(any(), eq(today), eq(5)))
                .thenReturn(List.of(overdueOlder, overdueNewer));

        List<Task> inProgressTasks = new ArrayList<>();
        for (long id = 20; id < 25; id++) {
            inProgressTasks.add(task(id, "DOING", null, null, "MEDIUM", false));
        }
        when(taskMapper.selectInProgressTasks(any(), anyInt())).thenReturn(inProgressTasks);

        Plan planLater = plan(1L, "ACTIVE", today.plusDays(5));
        Plan planSooner = plan(2L, "ACTIVE", today.plusDays(1));
        Plan planNoDate = plan(4L, "ACTIVE", null);
        // mapper 的 wrapper 已过滤 status=DONE，这里模拟数据库返回结果
        when(planMapper.selectList(any())).thenReturn(List.of(planLater, planSooner, planNoDate));

        Review latestReview = new Review();
        latestReview.setId(1L);
        when(reviewMapper.selectOne(any())).thenReturn(latestReview);

        MetricsDto metrics = emptyMetrics();
        when(metricsService.compute()).thenReturn(metrics);
        when(habitService.listActive()).thenReturn(List.of());

        DashboardDto dashboard = dashboardService.build();

        assertThat(dashboard.todayTasks()).extracting(Task::getId)
                .containsExactly(1L, 2L, 3L);
        assertThat(dashboard.overdueTasks()).extracting(Task::getId)
                .containsExactly(10L, 11L);
        assertThat(dashboard.inProgress()).hasSize(5)
                .allSatisfy(task -> assertThat(task.getStatus()).isEqualTo("DOING"));
        assertThat(dashboard.weekPlans()).extracting(Plan::getId)
                .containsExactly(2L, 1L, 4L);
        assertThat(dashboard.latestReview()).isSameAs(latestReview);
        assertThat(dashboard.metrics()).isSameAs(metrics);
        assertThat(dashboard.habits()).isEmpty();
    }

    @Test
    @DisplayName("没有数据时各列表为空，最近复盘为 null")
    void buildWithNoData() {
        when(taskMapper.selectTodayTasks(any(), any(), anyInt())).thenReturn(List.of());
        when(taskMapper.selectOverdueTasks(any(), any(), anyInt())).thenReturn(List.of());
        when(taskMapper.selectInProgressTasks(any(), anyInt())).thenReturn(List.of());
        when(planMapper.selectList(any())).thenReturn(List.of());
        when(reviewMapper.selectOne(any())).thenReturn(null);
        when(metricsService.compute()).thenReturn(emptyMetrics());
        when(habitService.listActive()).thenReturn(List.of());

        DashboardDto dashboard = dashboardService.build();

        assertThat(dashboard.todayTasks()).isEmpty();
        assertThat(dashboard.overdueTasks()).isEmpty();
        assertThat(dashboard.inProgress()).isEmpty();
        assertThat(dashboard.weekPlans()).isEmpty();
        assertThat(dashboard.latestReview()).isNull();
    }

    private Task task(long id, String status, LocalDate plannedDate, LocalDate dueDate,
                      String priority, boolean focus) {
        Task task = new Task();
        task.setId(id);
        task.setName("任务" + id);
        task.setStatus(status);
        task.setPlannedDate(plannedDate);
        task.setDueDate(dueDate);
        task.setPriority(priority);
        task.setIsFocus(focus);
        return task;
    }

    private Plan plan(long id, String status, LocalDate targetDate) {
        Plan plan = new Plan();
        plan.setId(id);
        plan.setTitle("计划" + id);
        plan.setStatus(status);
        plan.setTargetDate(targetDate);
        return plan;
    }

    private MetricsDto emptyMetrics() {
        return new MetricsDto(0, 0, null, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, List.of());
    }
}
