package com.example.demo.service;

import com.example.demo.dto.AchievementsDto;
import com.example.demo.entity.Plan;
import com.example.demo.entity.Task;
import com.example.demo.mapper.PlanMapper;
import com.example.demo.mapper.TaskMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 学习成果聚合：近 6 个月趋势、正在学习的技能、月度 / 学科归档与本月习惯坚持。
 */
@ExtendWith(MockitoExtension.class)
class AchievementsServiceTest {

    @Mock
    private TaskMapper taskMapper;

    @Mock
    private PlanMapper planMapper;

    @Mock
    private HabitService habitService;

    private AchievementsService achievementsService;

    private LocalDate today;
    private YearMonth currentMonth;

    @BeforeEach
    void setUp() {
        achievementsService = new AchievementsService(taskMapper, planMapper, habitService);
        today = LocalDate.now();
        currentMonth = YearMonth.from(today);
    }

    @Test
    @DisplayName("按月份和学科归档已完成任务，并计算趋势与技能进度")
    void buildAggregatesAchievements() {
        Task readToday = task(1L, "精读第二章", "STUDY", "阅读", 60, today.atTime(9, 0), 10L);
        Task codeToday = task(2L, "泛型练习", "STUDY", "编程", 30, today.atTime(8, 0), 10L);
        Task personalToday = task(3L, "整理书桌", "PERSONAL", "生活", 20, today.atTime(7, 0), null);
        Task readLastMonth = task(4L, "读完第一章", "STUDY", "阅读", 40,
                currentMonth.minusMonths(1).atDay(10).atTime(19, 0), null);
        Task todo = task(5L, "未完成", "STUDY", "阅读", 0, null, null);

        when(taskMapper.selectList(any())).thenReturn(List.of(readToday, codeToday, personalToday, readLastMonth, todo));
        when(planMapper.selectList(any())).thenReturn(List.of(plan(10L, "TypeScript 类型体操", "编程", 40, today.minusDays(9))));
        when(habitService.statsBetween(any(), any())).thenReturn(List.of(
                new HabitService.HabitPeriodStat(1L, "晨读", "#2f6f5e", "书", 5, 8, 62.5)));

        AchievementsDto result = achievementsService.build();

        assertThat(result.totalCompletedTasks()).isEqualTo(4);
        assertThat(result.totalStudyMinutes()).isEqualTo(130);
        assertThat(result.currentMonthCompleted()).isEqualTo(3);
        assertThat(result.currentMonthStudyMinutes()).isEqualTo(90);

        assertThat(result.skills()).hasSize(1);
        AchievementsDto.SkillSummary skill = result.skills().get(0);
        assertThat(skill.title()).isEqualTo("TypeScript 类型体操");
        assertThat(skill.studyMinutes()).isEqualTo(90);
        assertThat(skill.dayNumber()).isEqualTo(10);

        assertThat(result.trend()).hasSize(6);
        assertThat(result.trend().get(5).month()).isEqualTo(currentMonth.toString());
        assertThat(result.trend().get(5).minutes()).isEqualTo(90);
        assertThat(result.trend().get(4).minutes()).isEqualTo(40);

        assertThat(result.habit().done()).isEqualTo(5);
        assertThat(result.habit().expected()).isEqualTo(8);
        assertThat(result.habit().adherenceRate()).isEqualTo(62.5);
        assertThat(result.habit().habits()).hasSize(1);

        assertThat(result.months()).hasSize(2);
        AchievementsDto.MonthArchive current = result.months().get(0);
        assertThat(current.month()).isEqualTo(currentMonth.toString());
        assertThat(current.completedTasks()).isEqualTo(3);
        assertThat(current.studyMinutes()).isEqualTo(90);
        assertThat(current.subjects()).extracting(AchievementsDto.SubjectGroup::subject)
                .contains("阅读", "编程", "生活");
        assertThat(result.months().get(1).completedTasks()).isEqualTo(1);
    }

    @Test
    @DisplayName("没有学习数据时返回空归档，趋势仍补齐 6 个月")
    void buildWithNoData() {
        when(taskMapper.selectList(any())).thenReturn(List.of());
        when(planMapper.selectList(any())).thenReturn(List.of());
        when(habitService.statsBetween(any(), any())).thenReturn(List.of());

        AchievementsDto result = achievementsService.build();

        assertThat(result.totalCompletedTasks()).isZero();
        assertThat(result.totalStudyMinutes()).isZero();
        assertThat(result.streakDays()).isZero();
        assertThat(result.skills()).isEmpty();
        assertThat(result.months()).isEmpty();
        assertThat(result.trend()).hasSize(6).allSatisfy(point -> assertThat(point.minutes()).isZero());
        assertThat(result.habit().adherenceRate()).isZero();
    }

    private Task task(long id, String name, String type, String subject, int actualMinutes,
                      LocalDateTime completedAt, Long planId) {
        Task task = new Task();
        task.setId(id);
        task.setName(name);
        task.setType(type);
        task.setSubject(subject);
        task.setActualMinutes(actualMinutes);
        task.setStatus(completedAt == null ? "TODO" : "DONE");
        task.setCompletedAt(completedAt);
        task.setPlanId(planId);
        return task;
    }

    private Plan plan(long id, String title, String category, int progress, LocalDate createdAt) {
        Plan plan = new Plan();
        plan.setId(id);
        plan.setKind("STUDY");
        plan.setStatus("ACTIVE");
        plan.setTitle(title);
        plan.setCategory(category);
        plan.setProgress(progress);
        plan.setCreatedAt(createdAt.atStartOfDay());
        plan.setTargetDate(today.plusDays(20));
        return plan;
    }
}
