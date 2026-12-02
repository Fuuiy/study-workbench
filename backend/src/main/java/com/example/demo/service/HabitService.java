package com.example.demo.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.demo.common.UserContext;
import com.example.demo.common.Validation;
import com.example.demo.dto.HabitDto;
import com.example.demo.common.BusinessException;
import com.example.demo.common.ErrorCode;
import com.example.demo.entity.Habit;
import com.example.demo.entity.HabitLog;
import com.example.demo.mapper.HabitLogMapper;
import com.example.demo.mapper.HabitMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 习惯坚持率：完成次数 / 应完成次数；跳过（SKIPPED）不计入分母。
 */
@Service
public class HabitService {

    private final HabitMapper habitMapper;
    private final HabitLogMapper habitLogMapper;

    public HabitService(HabitMapper habitMapper, HabitLogMapper habitLogMapper) {
        this.habitMapper = habitMapper;
        this.habitLogMapper = habitLogMapper;
    }

    public List<HabitDto> listActive() {
        List<Habit> habits = habitMapper.selectList(Wrappers.lambdaQuery(Habit.class)
                .eq(Habit::getUserId, UserContext.getUserId())
                .eq(Habit::getArchived, false)
                .orderByAsc(Habit::getId));
        if (habits.isEmpty()) {
            return List.of();
        }
        LocalDate today = LocalDate.now();
        LocalDate weekStart = today.with(DayOfWeek.MONDAY);

        List<Long> ids = habits.stream().map(Habit::getId).toList();
        List<HabitLog> logs = habitLogMapper.selectList(Wrappers.lambdaQuery(HabitLog.class)
                .in(HabitLog::getHabitId, ids)
                .between(HabitLog::getLogDate, weekStart, today));

        Map<Long, List<HabitLog>> byHabit = new HashMap<>();
        for (HabitLog log : logs) {
            byHabit.computeIfAbsent(log.getHabitId(), key -> new ArrayList<>()).add(log);
        }

        List<HabitDto> result = new ArrayList<>();
        for (Habit habit : habits) {
            List<HabitLog> habitLogs = byHabit.getOrDefault(habit.getId(), List.of());
            LocalDate elapsedToday = today;
            int elapsedDays = (int) (elapsedToday.toEpochDay() - weekStart.toEpochDay()) + 1;
            int baseExpected = expectedTimes(habit, weekStart, elapsedDays);
            long skipped = habitLogs.stream().filter(log -> "SKIPPED".equals(log.getStatus())).count();
            int expected = Math.max(0, baseExpected - (int) skipped);
            int done = (int) habitLogs.stream().filter(log -> "DONE".equals(log.getStatus())).count();
            double adherence = expected == 0 ? 0 : round1(done * 100.0 / expected);

            HabitLog todayLog = habitLogs.stream()
                    .filter(log -> today.equals(log.getLogDate()))
                    .findFirst()
                    .orElse(null);

            result.add(new HabitDto(
                    habit.getId(),
                    habit.getName(),
                    habit.getType(),
                    habit.getTargetValue(),
                    habit.getUnit(),
                    habit.getFrequencyType(),
                    habit.getFrequencyConfig(),
                    habit.getColor(),
                    habit.getIcon(),
                    habit.getArchived(),
                    todayLog == null ? null : todayLog.getStatus(),
                    todayLog == null ? null : todayLog.getValue(),
                    done,
                    expected,
                    adherence
            ));
        }
        return result;
    }

    public Habit save(Habit habit) {
        if (!StringUtils.hasText(habit.getName())) {
            throw new BusinessException(ErrorCode.HABIT_NAME_REQUIRED, "习惯名称不能为空");
        }
        habit.setName(habit.getName().trim());
        Validation.requireMaxLength("习惯名称", habit.getName(), 100);
        habit.setType(Validation.requireOneOf("习惯类型", Validation.defaultIfBlank(habit.getType(), "BINARY"),
                "BINARY", "QUANTITY", "DURATION"));
        habit.setFrequencyType(Validation.requireOneOf("频率类型",
                Validation.defaultIfBlank(habit.getFrequencyType(), "DAILY"),
                "DAILY", "WEEKLY_DAYS", "WEEKLY_COUNT", "INTERVAL"));
        habit.setColor(Validation.defaultIfBlank(habit.getColor(), "#2f6f5e"));
        Validation.requireMaxLength("习惯颜色", habit.getColor(), 20);
        habit.setUnit(Validation.trimToNull(habit.getUnit()));
        Validation.requireMaxLength("习惯单位", habit.getUnit(), 20);
        habit.setIcon(Validation.trimToNull(habit.getIcon()));
        Validation.requireMaxLength("习惯图标", habit.getIcon(), 50);
        habit.setFrequencyConfig(Validation.trimToNull(habit.getFrequencyConfig()));
        Validation.requireMaxLength("频率配置", habit.getFrequencyConfig(), 100);
        validateFrequencyConfig(habit);
        if (habit.getTargetValue() != null && habit.getTargetValue().signum() < 0) {
            throw new BusinessException(ErrorCode.HABIT_VALUE_NEGATIVE, "习惯目标值不能为负数");
        }
        habit.setArchived(Boolean.TRUE.equals(habit.getArchived()));
        if (habit.getId() == null) {
            habit.setUserId(UserContext.getUserId());
            habit.setCreatedAt(LocalDateTime.now());
            habitMapper.insert(habit);
        } else {
            Habit existing = habitMapper.selectById(habit.getId());
            if (existing == null || !Objects.equals(existing.getUserId(), UserContext.getUserId())) {
                throw new BusinessException(ErrorCode.HABIT_NOT_FOUND, "习惯不存在");
            }
            habit.setUserId(existing.getUserId());
            habitMapper.updateById(habit);
        }
        return habit;
    }

    public void archive(Long id) {
        Habit habit = habitMapper.selectById(id);
        if (habit == null || !Objects.equals(habit.getUserId(), UserContext.getUserId())) {
            throw new BusinessException(ErrorCode.HABIT_NOT_FOUND, "习惯不存在");
        }
        habit.setArchived(true);
        habitMapper.updateById(habit);
    }

    public HabitLog log(Long habitId, HabitLog log) {
        Habit habit = habitMapper.selectById(habitId);
        if (habit == null || !Objects.equals(habit.getUserId(), UserContext.getUserId())) {
            throw new BusinessException(ErrorCode.HABIT_NOT_FOUND, "习惯不存在");
        }
        LocalDate date = log.getLogDate() == null ? LocalDate.now() : log.getLogDate();
        String status = Validation.requireOneOf("打卡状态",
                Validation.defaultIfBlank(log.getStatus(), "DONE"), "DONE", "SKIPPED");
        if (log.getValue() != null && log.getValue().signum() < 0) {
            throw new BusinessException(ErrorCode.HABIT_VALUE_NEGATIVE, "打卡数值不能为负数");
        }
        log.setNote(Validation.trimToNull(log.getNote()));
        Validation.requireMaxLength("打卡备注", log.getNote(), 200);

        HabitLog existing = habitLogMapper.selectOne(Wrappers.lambdaQuery(HabitLog.class)
                .eq(HabitLog::getHabitId, habitId)
                .eq(HabitLog::getUserId, UserContext.getUserId())
                .eq(HabitLog::getLogDate, date)
                .last("LIMIT 1"));
        if (existing == null) {
            log.setId(null);
            log.setUserId(UserContext.getUserId());
            log.setHabitId(habitId);
            log.setLogDate(date);
            log.setStatus(status);
            log.setCreatedAt(LocalDateTime.now());
            habitLogMapper.insert(log);
            return log;
        }
        existing.setStatus(status);
        existing.setValue(log.getValue());
        existing.setNote(log.getNote());
        habitLogMapper.updateById(existing);
        return existing;
    }

    public void removeLog(Long habitId, String date) {
        LocalDate logDate = StringUtils.hasText(date) ? LocalDate.parse(date) : LocalDate.now();
        habitLogMapper.delete(Wrappers.lambdaQuery(HabitLog.class)
                .eq(HabitLog::getHabitId, habitId)
                .eq(HabitLog::getUserId, UserContext.getUserId())
                .eq(HabitLog::getLogDate, logDate));
    }

    public double weeklyAdherenceRate() {
        List<HabitDto> habits = listActive();
        int expected = habits.stream().mapToInt(HabitDto::weekExpected).sum();
        int done = habits.stream().mapToInt(HabitDto::weekDone).sum();
        return expected == 0 ? 0 : Math.round(done * 1000.0 / expected) / 10.0;
    }

    public HabitDto findDto(Long id) {
        return listActive().stream().filter(habit -> habit.id().equals(id)).findFirst().orElse(null);
    }

    /**
     * 统计任意周期内的习惯坚持情况，口径与本周一致：完成次数 / 应完成次数，SKIPPED 不计入分母。
     * 只统计未归档习惯；未来日期不计入应完成次数（避免周初/月初被提前扣分）。
     */
    public Adherence adherenceBetween(LocalDate start, LocalDate end) {
        List<HabitPeriodStat> stats = statsBetween(start, end);
        int done = 0;
        int expected = 0;
        for (HabitPeriodStat stat : stats) {
            done += stat.done();
            expected += stat.expected();
        }
        return new Adherence(done, expected);
    }

    /**
     * 按习惯拆分任意周期内的完成情况，口径与本周一致：SKIPPED 不计入分母，未来日期不提前扣分。
     */
    public List<HabitPeriodStat> statsBetween(LocalDate start, LocalDate end) {
        if (start == null || end == null) {
            return List.of();
        }
        LocalDate today = LocalDate.now();
        LocalDate effectiveEnd = end.isAfter(today) ? today : end;
        if (effectiveEnd.isBefore(start)) {
            return List.of();
        }
        List<Habit> habits = habitMapper.selectList(Wrappers.lambdaQuery(Habit.class)
                .eq(Habit::getUserId, UserContext.getUserId())
                .eq(Habit::getArchived, false));
        if (habits.isEmpty()) {
            return List.of();
        }
        List<Long> ids = habits.stream().map(Habit::getId).toList();
        List<HabitLog> logs = habitLogMapper.selectList(Wrappers.lambdaQuery(HabitLog.class)
                .in(HabitLog::getHabitId, ids)
                .between(HabitLog::getLogDate, start, effectiveEnd));
        Map<Long, List<HabitLog>> byHabit = new HashMap<>();
        for (HabitLog log : logs) {
            byHabit.computeIfAbsent(log.getHabitId(), key -> new ArrayList<>()).add(log);
        }

        List<HabitPeriodStat> result = new ArrayList<>();
        for (Habit habit : habits) {
            List<HabitLog> habitLogs = byHabit.getOrDefault(habit.getId(), List.of());
            int baseExpected = expectedOccurrences(habit, start, effectiveEnd);
            long skipped = habitLogs.stream().filter(log -> "SKIPPED".equals(log.getStatus())).count();
            int expected = Math.max(0, baseExpected - (int) skipped);
            int done = (int) habitLogs.stream().filter(log -> "DONE".equals(log.getStatus())).count();
            double adherence = expected == 0 ? 0 : round1(done * 100.0 / expected);
            result.add(new HabitPeriodStat(
                    habit.getId(), habit.getName(), habit.getColor(), habit.getIcon(),
                    done, expected, adherence));
        }
        return result;
    }

    /** 周期内的习惯完成/应完成次数。 */
    public record Adherence(int done, int expected) {
    }

    /** 单个习惯在指定周期内的完成情况。 */
    public record HabitPeriodStat(
            Long id,
            String name,
            String color,
            String icon,
            int done,
            int expected,
            double adherenceRate
    ) {
    }

    private int expectedTimes(Habit habit, LocalDate weekStart, int elapsedDays) {
        return expectedOccurrences(habit, weekStart, weekStart.plusDays(elapsedDays - 1L));
    }

    /**
     * 周期内应完成次数（按频率类型计算）：DAILY 按天、WEEKLY_DAYS 按配置星期、
     * WEEKLY_COUNT 按每周 N 次折算、INTERVAL 按每 N 天向上取整。
     */
    private static int expectedOccurrences(Habit habit, LocalDate start, LocalDate end) {
        long days = ChronoUnit.DAYS.between(start, end) + 1;
        if (days <= 0) {
            return 0;
        }
        String frequency = habit.getFrequencyType() == null ? "DAILY" : habit.getFrequencyType();
        return switch (frequency) {
            case "WEEKLY_DAYS" -> countConfiguredWeekdays(habit.getFrequencyConfig(), start, end);
            case "WEEKLY_COUNT" -> {
                int times = 3;
                if (StringUtils.hasText(habit.getFrequencyConfig())) {
                    try {
                        times = Integer.parseInt(habit.getFrequencyConfig().trim());
                    } catch (NumberFormatException ignored) {
                        times = 3;
                    }
                }
                long weeks = (days + 6) / 7;
                yield (int) (Math.max(1, times) * weeks);
            }
            case "INTERVAL" -> {
                int interval = 2;
                if (StringUtils.hasText(habit.getFrequencyConfig())) {
                    try {
                        interval = Math.max(1, Integer.parseInt(habit.getFrequencyConfig().trim()));
                    } catch (NumberFormatException ignored) {
                        interval = 2;
                    }
                }
                yield (int) ((days + interval - 1) / interval);
            }
            default -> (int) days;
        };
    }

    private static int countConfiguredWeekdays(String config, LocalDate start, LocalDate end) {
        if (!StringUtils.hasText(config)) {
            return 0;
        }
        int count = 0;
        for (String part : config.split(",")) {
            try {
                int weekday = Integer.parseInt(part.trim());
                LocalDate date = start.with(DayOfWeek.of(weekday));
                if (date.isBefore(start)) {
                    date = date.plusWeeks(1);
                }
                for (LocalDate cursor = date; !cursor.isAfter(end); cursor = cursor.plusWeeks(1)) {
                    count++;
                }
            } catch (RuntimeException ignored) {
                // 配置不合法时跳过该项
            }
        }
        return count;
    }

    private void validateFrequencyConfig(Habit habit) {
        String frequency = habit.getFrequencyType();
        String config = habit.getFrequencyConfig();
        switch (frequency) {
            case "WEEKLY_DAYS" -> {
                if (!StringUtils.hasText(config)) {
                    throw new BusinessException(ErrorCode.HABIT_FREQUENCY_INVALID, "指定星期几的习惯至少需要选择一天");
                }
                for (String part : config.split(",")) {
                    int weekday;
                    try {
                        weekday = Integer.parseInt(part.trim());
                    } catch (NumberFormatException e) {
                        throw new BusinessException(ErrorCode.HABIT_FREQUENCY_INVALID,
                                "星期配置不合法：" + config + "，应为 1-7 的逗号分隔数字");
                    }
                    if (weekday < 1 || weekday > 7) {
                        throw new BusinessException(ErrorCode.HABIT_FREQUENCY_INVALID,
                                "星期配置不合法：" + config + "，应为 1-7 的逗号分隔数字");
                    }
                }
            }
            case "WEEKLY_COUNT" -> requirePositiveInt(config, "每周次数");
            case "INTERVAL" -> requirePositiveInt(config, "间隔天数");
            default -> {
                // DAILY 不需要配置
            }
        }
    }

    private void requirePositiveInt(String value, String field) {
        if (!StringUtils.hasText(value)) {
            throw new BusinessException(ErrorCode.HABIT_FREQUENCY_INVALID, field + "不能为空");
        }
        try {
            if (Integer.parseInt(value.trim()) < 1) {
                throw new BusinessException(ErrorCode.HABIT_FREQUENCY_INVALID, field + "必须为正整数");
            }
        } catch (NumberFormatException e) {
            throw new BusinessException(ErrorCode.HABIT_FREQUENCY_INVALID, field + "必须为正整数");
        }
    }

    private double round1(double value) {
        return Math.round(value * 10) / 10.0;
    }
}
