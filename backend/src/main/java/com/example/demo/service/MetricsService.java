package com.example.demo.service;

import com.example.demo.common.UserContext;
import com.example.demo.dto.HabitDto;
import com.example.demo.dto.MetricsDto;
import com.example.demo.mapper.DailyMinutesRow;
import com.example.demo.mapper.TaskMapper;
import com.example.demo.mapper.TaskMetricsRow;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 指标口径（与产品调研文档、README 一致）：
 * - 今日/本周学习时长：学习类任务（type=STUDY，空值按 STUDY）已完成任务的 actualMinutes，按 completedAt 归集；上周同比在上周为 0 时返回 null
 * - 承诺完成率：分母 = 本周一至今天已到期且未取消的任务（未到期不进分母），分子 = 其中已完成
 * - 计划执行率：分母 = plannedDate 落在本周且未取消的任务，分子 = 其中已完成
 * - 时长完成率：本周计划任务的 actualMinutes 合计 / estimatedMinutes 合计
 * - 估时偏差：本周完成任务的 actualMinutes 合计 / estimatedMinutes 合计（&gt;1 表示低估）
 * - 习惯坚持率：完成次数 / 应完成次数（SKIPPED 不计入分母）
 * 标量指标与近 7 天曲线全部下推到 SQL 聚合，不再加载全表任务到内存。
 */
@Service
public class MetricsService {

    private static final DateTimeFormatter MONTH_DAY = DateTimeFormatter.ofPattern("M/d");

    private final TaskMapper taskMapper;
    private final HabitService habitService;

    public MetricsService(TaskMapper taskMapper, HabitService habitService) {
        this.taskMapper = taskMapper;
        this.habitService = habitService;
    }

    public MetricsDto compute() {
        Long userId = UserContext.getUserId();
        LocalDate today = LocalDate.now();
        LocalDate weekStart = today.with(DayOfWeek.MONDAY);
        LocalDate weekEnd = weekStart.plusDays(6);
        LocalDate lastWeekStart = weekStart.minusWeeks(1);
        LocalDate lastWeekEnd = weekStart.minusDays(1);
        LocalDate dueLimit = today.isBefore(weekEnd) ? today : weekEnd;

        TaskMetricsRow row = taskMapper.selectMetrics(userId, today, weekStart, weekEnd,
                lastWeekStart, lastWeekEnd, dueLimit);

        int todayStudy = intValue(row.getTodayStudy());
        int weekStudy = intValue(row.getWeekStudy());
        int lastWeekStudy = intValue(row.getLastWeekStudy());
        int dueCount = intValue(row.getDueCount());
        int dueDone = intValue(row.getDueDone());
        int plannedCount = intValue(row.getPlannedCount());
        int plannedDone = intValue(row.getPlannedDone());
        int plannedEstimated = intValue(row.getPlannedEstimated());
        int plannedActual = intValue(row.getPlannedActual());
        int deviationEstimated = intValue(row.getDeviationEstimated());
        int deviationActual = intValue(row.getDeviationActual());
        int overdue = intValue(row.getOverdue());
        int active = intValue(row.getActive());
        int postponed = intValue(row.getPostponed());

        List<HabitDto> habits = habitService.listActive();
        int habitDone = habits.stream().mapToInt(HabitDto::weekDone).sum();
        int habitExpected = habits.stream().mapToInt(HabitDto::weekExpected).sum();

        Double weekChange = lastWeekStudy == 0 ? null
                : round1((weekStudy - lastWeekStudy) * 100.0 / lastWeekStudy);

        return new MetricsDto(
                todayStudy,
                weekStudy,
                weekChange,
                percentage(dueDone, dueCount),
                dueCount,
                dueDone,
                percentage(plannedDone, plannedCount),
                plannedCount,
                plannedDone,
                percentage(plannedActual, plannedEstimated),
                deviationEstimated == 0 ? 0 : round2((double) deviationActual / deviationEstimated),
                percentage(habitDone, habitExpected),
                habitDone,
                habitExpected,
                overdue,
                active,
                postponed,
                weeklyMinutes(userId, today)
        );
    }

    private List<MetricsDto.DailyMinutes> weeklyMinutes(Long userId, LocalDate today) {
        LocalDate start = today.minusDays(6);
        Map<String, Integer> minutesByDate = new HashMap<>();
        for (DailyMinutesRow row : taskMapper.selectDailyStudyMinutes(userId, start, today)) {
            minutesByDate.put(row.getDay(), intValue(row.getMinutes()));
        }
        List<MetricsDto.DailyMinutes> result = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate date = today.minusDays(i);
            result.add(new MetricsDto.DailyMinutes(date.toString(), date.format(MONTH_DAY),
                    minutesByDate.getOrDefault(date.toString(), 0)));
        }
        return result;
    }

    private int intValue(Long value) {
        return value == null ? 0 : value.intValue();
    }

    private double percentage(int numerator, int denominator) {
        return denominator == 0 ? 0 : Math.round(numerator * 1000.0 / denominator) / 10.0;
    }

    private double round1(double value) {
        return Math.round(value * 10) / 10.0;
    }

    private double round2(double value) {
        return Math.round(value * 100) / 100.0;
    }
}
