package com.example.demo.service;

import com.example.demo.dto.ReviewSummaryDto;
import com.example.demo.entity.Review;
import com.example.demo.entity.Task;
import com.example.demo.mapper.ReviewMapper;
import com.example.demo.mapper.TaskMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 复盘周期归一化 + 自动摘要口径测试。
 */
@ExtendWith(MockitoExtension.class)
class ReviewServiceTest {

    @Mock
    private ReviewMapper reviewMapper;

    @Mock
    private TaskMapper taskMapper;

    @Mock
    private HabitService habitService;

    @InjectMocks
    private ReviewService reviewService;

    private LocalDate today;
    private LocalDate weekStart;

    @BeforeEach
    void setUp() {
        today = LocalDate.now();
        weekStart = today.with(DayOfWeek.MONDAY);
    }

    @Test
    @DisplayName("新建周复盘时把周期归一到周一到周日")
    void saveWeekNormalizesPeriod() {
        Review review = review("WEEK", today);
        when(reviewMapper.selectOne(any())).thenReturn(null);

        Review saved = reviewService.save(review);

        assertThat(saved.getPeriodStart()).isEqualTo(weekStart);
        assertThat(saved.getPeriodEnd()).isEqualTo(weekStart.plusDays(6));
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
        verify(reviewMapper).insert(saved);
    }

    @Test
    @DisplayName("新建月复盘时把周期归一到月初到月末")
    void saveMonthNormalizesPeriod() {
        Review review = review("MONTH", today);
        when(reviewMapper.selectOne(any())).thenReturn(null);

        Review saved = reviewService.save(review);

        assertThat(saved.getPeriodStart()).isEqualTo(today.withDayOfMonth(1));
        assertThat(saved.getPeriodEnd()).isEqualTo(today.withDayOfMonth(today.lengthOfMonth()));
    }

    @Test
    @DisplayName("未知类型被拒绝，心情/精力限制在 1-5")
    void saveRejectsUnknownType() {
        Review review = review("YEAR", today);

        assertThatThrownBy(() -> reviewService.save(review))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("复盘类型 取值不合法");
        verify(reviewMapper, never()).insert(any(Review.class));
    }

    @Test
    @DisplayName("日复盘心情/精力限制在 1-5")
    void saveClampsScores() {
        LocalDate anchor = today.minusDays(2);
        Review review = review("DAY", anchor);
        review.setMood(9);
        review.setEnergy(0);
        when(reviewMapper.selectOne(any())).thenReturn(null);

        Review saved = reviewService.save(review);

        assertThat(saved.getType()).isEqualTo("DAY");
        assertThat(saved.getPeriodStart()).isEqualTo(anchor);
        assertThat(saved.getPeriodEnd()).isEqualTo(anchor);
        assertThat(saved.getMood()).isEqualTo(5);
        assertThat(saved.getEnergy()).isEqualTo(1);
    }

    @Test
    @DisplayName("复盘类型为空时拒绝保存")
    void saveRejectsBlankType() {
        Review review = review(null, today);

        assertThatThrownBy(() -> reviewService.save(review))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("复盘类型不能为空");
        verify(reviewMapper, never()).insert(any(Review.class));
    }

    @Test
    @DisplayName("同类型同周期已存在时覆盖原记录")
    void saveUpdatesExistingPeriod() {
        Review existing = review("WEEK", today);
        existing.setId(7L);
        existing.setCreatedAt(today.minusDays(10).atStartOfDay());
        when(reviewMapper.selectOne(any())).thenReturn(existing);

        Review review = review("WEEK", today);
        review.setWins("完成两章");
        Review saved = reviewService.save(review);

        assertThat(saved.getId()).isEqualTo(7L);
        assertThat(saved.getCreatedAt()).isEqualTo(existing.getCreatedAt());
        assertThat(saved.getUpdatedAt()).isNotNull();
        verify(reviewMapper).updateById(saved);
        verify(reviewMapper, never()).insert(any(Review.class));
    }

    @Test
    @DisplayName("并发保存命中唯一键时改为更新已存在记录，不返回 500")
    void saveConcurrentDuplicateUpdatesExisting() {
        Review existing = review("WEEK", today);
        existing.setId(9L);
        existing.setCreatedAt(today.minusDays(20).atStartOfDay());
        // 第一次查询不存在，插入时命中并发写入的唯一键，再次查询拿到对方插入的记录
        when(reviewMapper.selectOne(any())).thenReturn(null, existing);
        when(reviewMapper.insert(any(Review.class))).thenThrow(new DuplicateKeyException("duplicate"));

        Review review = review("WEEK", today);
        review.setWins("并发保存");
        Review saved = reviewService.save(review);

        assertThat(saved.getId()).isEqualTo(9L);
        assertThat(saved.getCreatedAt()).isEqualTo(existing.getCreatedAt());
        verify(reviewMapper).updateById(saved);
    }

    @Test
    @DisplayName("更新不存在的复盘时抛出异常")
    void updateRejectsMissingReview() {
        when(reviewMapper.selectById(8L)).thenReturn(null);

        assertThatThrownBy(() -> reviewService.update(8L, review("DAY", today)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("复盘不存在");
    }

    @Test
    @DisplayName("列表按类型过滤并返回 mapper 结果")
    void listDelegatesToMapper() {
        Review review = review("DAY", today);
        when(reviewMapper.selectList(any())).thenReturn(List.of(review));

        assertThat(reviewService.list("DAY")).containsExactly(review);
    }

    @Test
    @DisplayName("周复盘摘要：计划/完成/学习时长/逾期/取消/习惯")
    void summaryWeekAggregatesTasksAndHabits() {
        Task doneToday = task("DONE", today, null, 30, today.atTime(10, 0));
        Task todoThisWeek = task("TODO", weekStart, today.minusDays(10), 20, null);
        Task cancelled = task("CANCELLED", today, null, 20, null);

        when(taskMapper.selectList(any())).thenReturn(List.of(doneToday, todoThisWeek, cancelled));
        when(habitService.adherenceBetween(weekStart, weekStart.plusDays(6)))
                .thenReturn(new HabitService.Adherence(2, 5));

        ReviewSummaryDto summary = reviewService.summary("WEEK", today);

        assertThat(summary.type()).isEqualTo("WEEK");
        assertThat(summary.periodStart()).isEqualTo(weekStart);
        assertThat(summary.periodEnd()).isEqualTo(weekStart.plusDays(6));
        assertThat(summary.plannedTasks()).isEqualTo(2);
        assertThat(summary.completedTasks()).isEqualTo(1);
        assertThat(summary.studyMinutes()).isEqualTo(30);
        assertThat(summary.habitDone()).isEqualTo(2);
        assertThat(summary.habitExpected()).isEqualTo(5);
        assertThat(summary.overdueTasks()).isEqualTo(1);
        assertThat(summary.cancelledTasks()).isEqualTo(1);
    }

    @Test
    @DisplayName("日复盘摘要：习惯统计复用同一套周期口径，范围限定当天")
    void summaryDayUsesDayRangeForHabits() {
        Task doneToday = task("DONE", today, null, 15, today.atTime(8, 0));
        when(taskMapper.selectList(any())).thenReturn(List.of(doneToday));
        when(habitService.adherenceBetween(today, today))
                .thenReturn(new HabitService.Adherence(1, 2));

        ReviewSummaryDto summary = reviewService.summary("DAY", today);

        assertThat(summary.type()).isEqualTo("DAY");
        assertThat(summary.periodStart()).isEqualTo(today);
        assertThat(summary.periodEnd()).isEqualTo(today);
        assertThat(summary.plannedTasks()).isEqualTo(1);
        assertThat(summary.completedTasks()).isEqualTo(1);
        assertThat(summary.studyMinutes()).isEqualTo(15);
        assertThat(summary.habitDone()).isEqualTo(1);
        assertThat(summary.habitExpected()).isEqualTo(2);
    }

    @Test
    @DisplayName("月复盘摘要：周期为整月，习惯统计交给周期坚持率")
    void summaryMonthUsesMonthPeriod() {
        LocalDate monthStart = today.withDayOfMonth(1);
        LocalDate monthEnd = today.withDayOfMonth(today.lengthOfMonth());
        when(taskMapper.selectList(any())).thenReturn(List.of());
        when(habitService.adherenceBetween(monthStart, monthEnd))
                .thenReturn(new HabitService.Adherence(3, 0));

        ReviewSummaryDto summary = reviewService.summary("MONTH", today);

        assertThat(summary.type()).isEqualTo("MONTH");
        assertThat(summary.periodStart()).isEqualTo(monthStart);
        assertThat(summary.periodEnd()).isEqualTo(monthEnd);
        assertThat(summary.habitDone()).isEqualTo(3);
        assertThat(summary.habitExpected()).isZero();
    }

    @Test
    @DisplayName("摘要类型非法时返回参数错误")
    void summaryRejectsInvalidType() {
        assertThatThrownBy(() -> reviewService.summary("YEAR", today))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("type 取值不合法");
    }

    @Test
    @DisplayName("参数缺省时按日复盘 + 今天处理")
    void summaryDefaultsToDayAndToday() {
        when(taskMapper.selectList(any())).thenReturn(List.of());
        when(habitService.adherenceBetween(today, today)).thenReturn(new HabitService.Adherence(0, 0));

        ReviewSummaryDto summary = reviewService.summary(null, null);

        assertThat(summary.type()).isEqualTo("DAY");
        assertThat(summary.periodStart()).isEqualTo(today);
        assertThat(summary.periodEnd()).isEqualTo(today);
    }

    @Test
    @DisplayName("删除复盘：不存在时抛出异常，存在时调用 mapper")
    void deleteDelegatesToMapper() {
        when(reviewMapper.selectById(3L)).thenReturn(review("DAY", today));
        reviewService.delete(3L);
        verify(reviewMapper).deleteById(3L);

        when(reviewMapper.selectById(4L)).thenReturn(null);
        assertThatThrownBy(() -> reviewService.delete(4L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("复盘不存在");
    }

    private Review review(String type, LocalDate periodStart) {
        Review review = new Review();
        review.setType(type);
        review.setPeriodStart(periodStart);
        return review;
    }

    private Task task(String status, LocalDate plannedDate, LocalDate dueDate,
                      int actualMinutes, LocalDateTime completedAt) {
        Task task = new Task();
        task.setName("任务");
        task.setStatus(status);
        task.setPlannedDate(plannedDate);
        task.setDueDate(dueDate);
        task.setActualMinutes(actualMinutes);
        task.setCompletedAt(completedAt);
        return task;
    }
}
