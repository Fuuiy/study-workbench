package com.example.demo.service;

import com.example.demo.dto.HabitDto;
import com.example.demo.entity.Habit;
import com.example.demo.entity.HabitLog;
import com.example.demo.mapper.HabitLogMapper;
import com.example.demo.mapper.HabitMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 习惯坚持率口径：完成次数 / 应完成次数，SKIPPED 不计入分母。
 * 应完成次数按频率类型计算：DAILY / WEEKLY_DAYS / WEEKLY_COUNT / INTERVAL。
 */
@ExtendWith(MockitoExtension.class)
class HabitServiceTest {

    @Mock
    private HabitMapper habitMapper;

    @Mock
    private HabitLogMapper habitLogMapper;

    private HabitService habitService;

    private LocalDate today;
    private LocalDate weekStart;
    private int elapsedDays;

    @BeforeEach
    void setUp() {
        habitService = new HabitService(habitMapper, habitLogMapper);
        today = LocalDate.now();
        weekStart = today.with(DayOfWeek.MONDAY);
        elapsedDays = (int) (today.toEpochDay() - weekStart.toEpochDay()) + 1;
    }

    @Test
    @DisplayName("DAILY：应完成次数等于本周已过天数")
    void dailyHabitExpectsElapsedDays() {
        when(habitMapper.selectList(any())).thenReturn(List.of(habit(1L, "DAILY", null)));
        when(habitLogMapper.selectList(any())).thenReturn(List.of());

        HabitDto dto = habitService.listActive().get(0);

        assertThat(dto.weekExpected()).isEqualTo(elapsedDays);
        assertThat(dto.weekDone()).isZero();
        assertThat(dto.weekAdherence()).isZero();
    }

    @Test
    @DisplayName("WEEKLY_COUNT：按配置次数计算，跳过不计入分母")
    void weeklyCountHabitExcludesSkipped() {
        when(habitMapper.selectList(any())).thenReturn(List.of(habit(1L, "WEEKLY_COUNT", "4")));
        when(habitLogMapper.selectList(any()))
                .thenReturn(List.of(log(1L, today, "DONE"), log(1L, weekStart, "SKIPPED")));

        HabitDto dto = habitService.listActive().get(0);

        assertThat(dto.weekExpected()).isEqualTo(3);
        assertThat(dto.weekDone()).isEqualTo(1);
        assertThat(dto.weekAdherence()).isEqualTo(33.3);
    }

    @Test
    @DisplayName("WEEKLY_DAYS：只统计本周已到达的星期")
    void weeklyDaysHabitCountsReachedWeekdays() {
        when(habitMapper.selectList(any())).thenReturn(List.of(habit(1L, "WEEKLY_DAYS", "1")));
        when(habitLogMapper.selectList(any())).thenReturn(List.of(log(1L, today, "DONE")));

        HabitDto dto = habitService.listActive().get(0);

        // 周一永远在本周且已到达
        assertThat(dto.weekExpected()).isEqualTo(1);
        assertThat(dto.weekDone()).isEqualTo(1);
        assertThat(dto.weekAdherence()).isEqualTo(100.0);
    }

    @Test
    @DisplayName("WEEKLY_DAYS：非法配置被忽略")
    void weeklyDaysHabitIgnoresInvalidConfig() {
        when(habitMapper.selectList(any())).thenReturn(List.of(habit(1L, "WEEKLY_DAYS", "x,1")));
        when(habitLogMapper.selectList(any())).thenReturn(List.of());

        HabitDto dto = habitService.listActive().get(0);

        assertThat(dto.weekExpected()).isEqualTo(1);
    }

    @Test
    @DisplayName("INTERVAL：按每 N 天向上取整计算应完成次数")
    void intervalHabitRoundsUp() {
        when(habitMapper.selectList(any())).thenReturn(List.of(habit(1L, "INTERVAL", "2")));
        when(habitLogMapper.selectList(any())).thenReturn(List.of());

        HabitDto dto = habitService.listActive().get(0);

        assertThat(dto.weekExpected()).isEqualTo((elapsedDays + 1) / 2);
    }

    @Test
    @DisplayName("INTERVAL：非法配置回退为每 2 天")
    void intervalHabitFallsBackToTwoDays() {
        when(habitMapper.selectList(any())).thenReturn(List.of(habit(1L, "INTERVAL", "abc")));
        when(habitLogMapper.selectList(any())).thenReturn(List.of());

        HabitDto dto = habitService.listActive().get(0);

        assertThat(dto.weekExpected()).isEqualTo((elapsedDays + 1) / 2);
    }

    @Test
    @DisplayName("返回今日打卡状态与数值")
    void exposesTodayLog() {
        HabitLog todayLog = log(1L, today, "DONE");
        todayLog.setValue(new BigDecimal("25"));
        when(habitMapper.selectList(any())).thenReturn(List.of(habit(1L, "WEEKLY_COUNT", "3")));
        when(habitLogMapper.selectList(any())).thenReturn(List.of(todayLog));

        HabitDto dto = habitService.listActive().get(0);

        assertThat(dto.todayStatus()).isEqualTo("DONE");
        assertThat(dto.todayValue()).isEqualByComparingTo("25");
    }

    @Test
    @DisplayName("习惯名称为空或更新不存在的习惯时抛出异常")
    void saveValidatesNameAndExistence() {
        Habit blank = new Habit();
        blank.setName("   ");
        assertThatThrownBy(() -> habitService.save(blank))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("习惯名称不能为空");

        Habit missing = new Habit();
        missing.setId(99L);
        missing.setName("晨读");
        when(habitMapper.selectById(99L)).thenReturn(null);
        assertThatThrownBy(() -> habitService.save(missing))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("习惯不存在");
        verify(habitMapper, never()).updateById(any(Habit.class));
    }

    @Test
    @DisplayName("新建习惯时补齐默认字段并入库")
    void saveAppliesDefaults() {
        Habit habit = new Habit();
        habit.setName("  晨读  ");

        habitService.save(habit);

        assertThat(habit.getName()).isEqualTo("晨读");
        assertThat(habit.getType()).isEqualTo("BINARY");
        assertThat(habit.getFrequencyType()).isEqualTo("DAILY");
        assertThat(habit.getColor()).isEqualTo("#2f6f5e");
        assertThat(habit.getArchived()).isFalse();
        assertThat(habit.getCreatedAt()).isNotNull();
        verify(habitMapper).insert(habit);
    }

    @Test
    @DisplayName("打卡：首次插入，同日重复提交覆盖原记录")
    void logCreatesThenOverwrites() {
        when(habitMapper.selectById(1L)).thenReturn(habit(1L, "DAILY", null));
        when(habitLogMapper.selectOne(any())).thenReturn(null);

        HabitLog first = new HabitLog();
        first.setId(100L);
        first.setValue(new BigDecimal("20"));

        HabitLog saved = habitService.log(1L, first);

        assertThat(saved.getId()).isNull();
        assertThat(saved.getHabitId()).isEqualTo(1L);
        assertThat(saved.getLogDate()).isEqualTo(today);
        assertThat(saved.getStatus()).isEqualTo("DONE");
        assertThat(saved.getCreatedAt()).isNotNull();
        verify(habitLogMapper).insert(first);

        HabitLog existing = log(1L, today, "DONE");
        existing.setId(7L);
        when(habitLogMapper.selectOne(any())).thenReturn(existing);

        HabitLog overwrite = new HabitLog();
        overwrite.setStatus("SKIPPED");
        overwrite.setNote("今天太忙");

        HabitLog updated = habitService.log(1L, overwrite);

        assertThat(updated.getId()).isEqualTo(7L);
        assertThat(updated.getStatus()).isEqualTo("SKIPPED");
        assertThat(updated.getNote()).isEqualTo("今天太忙");
        verify(habitLogMapper).updateById(existing);
        verify(habitLogMapper, never()).insert(overwrite);
    }

    @Test
    @DisplayName("打卡习惯不存在时抛出异常")
    void logRejectsMissingHabit() {
        when(habitMapper.selectById(2L)).thenReturn(null);

        assertThatThrownBy(() -> habitService.log(2L, new HabitLog()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("习惯不存在");
    }

    @Test
    @DisplayName("撤销打卡支持指定日期与默认今天")
    void removeLogSupportsDateOrDefault() {
        habitService.removeLog(1L, "2026-12-01");
        habitService.removeLog(1L, null);

        verify(habitLogMapper, times(2)).delete(any());
    }

    @Test
    @DisplayName("本周习惯坚持率按所有活跃习惯汇总")
    void weeklyAdherenceRateAggregatesHabits() {
        when(habitMapper.selectList(any())).thenReturn(List.of(
                habit(1L, "WEEKLY_COUNT", "4"),
                habit(2L, "WEEKLY_COUNT", "2")));
        when(habitLogMapper.selectList(any())).thenReturn(List.of(
                log(1L, today, "DONE"),
                log(1L, weekStart, "DONE"),
                log(2L, today, "SKIPPED")));

        // 应完成 4 + (2 - 1) = 5，完成 2
        assertThat(habitService.weeklyAdherenceRate()).isEqualTo(40.0);
    }

    private Habit habit(long id, String frequencyType, String frequencyConfig) {
        Habit habit = new Habit();
        habit.setId(id);
        habit.setName("习惯" + id);
        habit.setType("BINARY");
        habit.setFrequencyType(frequencyType);
        habit.setFrequencyConfig(frequencyConfig);
        habit.setArchived(false);
        return habit;
    }

    private HabitLog log(long habitId, LocalDate date, String status) {
        HabitLog log = new HabitLog();
        log.setHabitId(habitId);
        log.setLogDate(date);
        log.setStatus(status);
        return log;
    }
}
