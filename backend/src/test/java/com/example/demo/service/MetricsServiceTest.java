package com.example.demo.service;

import com.example.demo.dto.HabitDto;
import com.example.demo.dto.MetricsDto;
import com.example.demo.mapper.DailyMinutesRow;
import com.example.demo.mapper.TaskMapper;
import com.example.demo.mapper.TaskMetricsRow;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * 指标口径单元测试：不依赖数据库，TaskMapper / HabitService 均为 mock。
 * 标量指标由 SQL 聚合返回，本测试校验聚合结果到指标公式的映射与舍入口径；
 * SQL 与原内存聚合的数值一致性由真实数据库对比验证。
 */
@ExtendWith(MockitoExtension.class)
class MetricsServiceTest {

    private static final DateTimeFormatter MONTH_DAY = DateTimeFormatter.ofPattern("M/d");

    @Mock
    private TaskMapper taskMapper;

    @Mock
    private HabitService habitService;

    private MetricsService metricsService;

    private LocalDate today;
    private LocalDate weekStart;

    @BeforeEach
    void setUp() {
        metricsService = new MetricsService(taskMapper, habitService);
        today = LocalDate.now();
        weekStart = today.with(DayOfWeek.MONDAY);
    }

    @Test
    @DisplayName("五项核心指标按既定口径计算")
    void computeAllMetrics() {
        when(taskMapper.selectMetrics(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(row(90L, 90L, 40L, 60L, 90L, 2L, 1L, 2L, 1L, 80L, 90L, 3L, 1L, 3L));
        when(taskMapper.selectDailyStudyMinutes(any(), any(), any()))
                .thenReturn(List.of(daily(today, 90L)));
        when(habitService.listActive()).thenReturn(List.of(habit(1, 3, 4), habit(2, 1, 2)));

        MetricsDto metrics = metricsService.compute();

        // 学习时长：只汇总「已完成任务的实际时长」
        assertThat(metrics.todayStudyMinutes()).isEqualTo(90);
        assertThat(metrics.weekStudyMinutes()).isEqualTo(90);
        assertThat(metrics.weekChangePercent()).isEqualTo(125.0);

        // 承诺完成率：本周到期且未取消 2 个，完成 1 个
        assertThat(metrics.dueCount()).isEqualTo(2);
        assertThat(metrics.dueDoneCount()).isEqualTo(1);
        assertThat(metrics.commitmentCompletionRate()).isEqualTo(50.0);

        // 计划执行率：计划日期在本周且未取消 2 个，完成 1 个
        assertThat(metrics.plannedTaskCount()).isEqualTo(2);
        assertThat(metrics.plannedDoneCount()).isEqualTo(1);
        assertThat(metrics.planExecutionRate()).isEqualTo(50.0);

        // 时长完成率：本周计划任务实际 90 / 预计 80
        assertThat(metrics.durationCompletionRate()).isEqualTo(112.5);

        // 估时偏差：本周完成任务实际 90 / 预计 60
        assertThat(metrics.estimationDeviation()).isEqualTo(1.5);

        // 习惯坚持率：完成 4 / 应完成 6
        assertThat(metrics.habitDone()).isEqualTo(4);
        assertThat(metrics.habitExpected()).isEqualTo(6);
        assertThat(metrics.habitAdherenceRate()).isEqualTo(66.7);

        // 活跃/逾期/顺延
        assertThat(metrics.activeTasks()).isEqualTo(3);
        assertThat(metrics.overdueTasks()).isEqualTo(1);
        assertThat(metrics.postponedTotal()).isEqualTo(3);

        // 近 7 天曲线：最后一天是今天
        assertThat(metrics.weekly()).hasSize(7);
        assertThat(metrics.weekly().get(6).date()).isEqualTo(today.toString());
        assertThat(metrics.weekly().get(6).label()).isEqualTo(today.format(MONTH_DAY));
        assertThat(metrics.weekly().get(6).minutes()).isEqualTo(90);
        assertThat(metrics.weekly().get(0).date()).isEqualTo(today.minusDays(6).toString());
    }

    @Test
    @DisplayName("没有任何数据时各比例为 0，周同比为 null")
    void computeWithNoData() {
        when(taskMapper.selectMetrics(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(row(null, null, null, null, null, null, null, null, null,
                        null, null, null, null, null));
        when(taskMapper.selectDailyStudyMinutes(any(), any(), any())).thenReturn(List.of());
        when(habitService.listActive()).thenReturn(List.of());

        MetricsDto metrics = metricsService.compute();

        assertThat(metrics.todayStudyMinutes()).isZero();
        assertThat(metrics.weekStudyMinutes()).isZero();
        assertThat(metrics.weekChangePercent()).isNull();
        assertThat(metrics.commitmentCompletionRate()).isZero();
        assertThat(metrics.planExecutionRate()).isZero();
        assertThat(metrics.durationCompletionRate()).isZero();
        assertThat(metrics.estimationDeviation()).isZero();
        assertThat(metrics.habitAdherenceRate()).isZero();
        assertThat(metrics.weekly()).hasSize(7).allSatisfy(day -> assertThat(day.minutes()).isZero());
    }

    @Test
    @DisplayName("到期日/计划日不在本周的任务不进入分母，取消任务完全排除")
    void computeIgnoresTasksOutsideCurrentWeek() {
        when(taskMapper.selectMetrics(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(row(25L, 25L, 0L, 60L, 25L, 0L, 0L, 0L, 0L, 0L, 0L, 1L, 0L, 0L));
        when(taskMapper.selectDailyStudyMinutes(any(), any(), any()))
                .thenReturn(List.of(daily(today, 25L)));
        when(habitService.listActive()).thenReturn(List.of());

        MetricsDto metrics = metricsService.compute();

        assertThat(metrics.dueCount()).isZero();
        assertThat(metrics.plannedTaskCount()).isZero();
        assertThat(metrics.commitmentCompletionRate()).isZero();
        assertThat(metrics.planExecutionRate()).isZero();
        assertThat(metrics.durationCompletionRate()).isZero();
        assertThat(metrics.todayStudyMinutes()).isEqualTo(25);
        assertThat(metrics.activeTasks()).isEqualTo(1);
    }

    @Test
    @DisplayName("周一当天的到期任务计入本周承诺分母")
    void computeCountsDueOnWeekStart() {
        when(taskMapper.selectMetrics(any(), any(), eq(weekStart), any(), any(), any(), any()))
                .thenReturn(row(0L, 0L, 0L, 40L, 30L, 1L, 1L, 0L, 0L, 0L, 0L, 0L, 0L, 0L));
        when(taskMapper.selectDailyStudyMinutes(any(), any(), any())).thenReturn(List.of());
        when(habitService.listActive()).thenReturn(List.of());

        MetricsDto metrics = metricsService.compute();

        assertThat(metrics.dueCount()).isEqualTo(1);
        assertThat(metrics.dueDoneCount()).isEqualTo(1);
        assertThat(metrics.commitmentCompletionRate()).isEqualTo(100.0);
        assertThat(metrics.planExecutionRate()).isZero();
        assertThat(metrics.estimationDeviation()).isEqualTo(0.75);
    }

    private TaskMetricsRow row(Long todayStudy, Long weekStudy, Long lastWeekStudy,
                               Long deviationEstimated, Long deviationActual,
                               Long dueCount, Long dueDone, Long plannedCount, Long plannedDone,
                               Long plannedEstimated, Long plannedActual,
                               Long active, Long overdue, Long postponed) {
        TaskMetricsRow row = new TaskMetricsRow();
        row.setTodayStudy(todayStudy);
        row.setWeekStudy(weekStudy);
        row.setLastWeekStudy(lastWeekStudy);
        row.setDeviationEstimated(deviationEstimated);
        row.setDeviationActual(deviationActual);
        row.setDueCount(dueCount);
        row.setDueDone(dueDone);
        row.setPlannedCount(plannedCount);
        row.setPlannedDone(plannedDone);
        row.setPlannedEstimated(plannedEstimated);
        row.setPlannedActual(plannedActual);
        row.setActive(active);
        row.setOverdue(overdue);
        row.setPostponed(postponed);
        return row;
    }

    private DailyMinutesRow daily(LocalDate date, Long minutes) {
        DailyMinutesRow row = new DailyMinutesRow();
        row.setDay(date.toString());
        row.setMinutes(minutes);
        return row;
    }

    private HabitDto habit(long id, int weekDone, int weekExpected) {
        return new HabitDto(id, "习惯" + id, "BINARY", BigDecimal.ONE, "次", "DAILY", null,
                "#2f6f5e", "书", false, null, null, weekDone, weekExpected, 0);
    }
}
