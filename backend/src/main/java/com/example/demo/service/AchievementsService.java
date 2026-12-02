package com.example.demo.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.demo.common.UserContext;
import com.example.demo.dto.AchievementsDto;
import com.example.demo.entity.Plan;
import com.example.demo.entity.Task;
import com.example.demo.mapper.PlanMapper;
import com.example.demo.mapper.TaskMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * 学习成果聚合：正在学习的技能、近 6 个月学习时长趋势、本月习惯坚持情况，
 * 以及按月份和学科归档的已完成任务。
 */
@Service
public class AchievementsService {

    private static final DateTimeFormatter MONTH_LABEL = DateTimeFormatter.ofPattern("yyyy 年 M 月");
    private static final DateTimeFormatter SHORT_MONTH = DateTimeFormatter.ofPattern("M 月");

    private final TaskMapper taskMapper;
    private final PlanMapper planMapper;
    private final HabitService habitService;

    public AchievementsService(TaskMapper taskMapper, PlanMapper planMapper, HabitService habitService) {
        this.taskMapper = taskMapper;
        this.planMapper = planMapper;
        this.habitService = habitService;
    }

    public AchievementsDto build() {
        LocalDate today = LocalDate.now();
        YearMonth currentMonth = YearMonth.from(today);
        Long userId = UserContext.getUserId();

        List<Task> tasks = taskMapper.selectList(Wrappers.lambdaQuery(Task.class)
                .eq(Task::getUserId, userId));
        List<Task> completed = tasks.stream()
                .filter(LearningStats::isCompleted)
                .sorted(Comparator.comparing(Task::getCompletedAt).reversed())
                .collect(Collectors.toList());

        int totalStudyMinutes = completed.stream().mapToInt(LearningStats::studyMinutes).sum();
        int currentMonthCompleted = 0;
        int currentMonthStudy = 0;
        for (Task task : completed) {
            if (YearMonth.from(task.getCompletedAt()).equals(currentMonth)) {
                currentMonthCompleted++;
                currentMonthStudy += LearningStats.studyMinutes(task);
            }
        }

        List<AchievementsDto.SkillSummary> skills = buildSkills(userId, completed, today);

        return new AchievementsDto(
                completed.size(),
                totalStudyMinutes,
                LearningStats.streakDays(tasks),
                currentMonthCompleted,
                currentMonthStudy,
                skills,
                buildTrend(completed, currentMonth),
                buildHabit(currentMonth),
                buildMonths(completed)
        );
    }

    private List<AchievementsDto.SkillSummary> buildSkills(Long userId, List<Task> completed, LocalDate today) {
        List<Plan> plans = planMapper.selectList(Wrappers.lambdaQuery(Plan.class)
                .eq(Plan::getUserId, userId)
                .eq(Plan::getKind, "STUDY")
                .eq(Plan::getStatus, "ACTIVE"));
        List<AchievementsDto.SkillSummary> skills = new ArrayList<>();
        for (Plan plan : plans) {
            int studyMinutes = completed.stream()
                    .filter(task -> plan.getId().equals(task.getPlanId()))
                    .mapToInt(LearningStats::studyMinutes)
                    .sum();
            int dayNumber = plan.getCreatedAt() == null ? 1
                    : (int) ChronoUnit.DAYS.between(plan.getCreatedAt().toLocalDate(), today) + 1;
            skills.add(new AchievementsDto.SkillSummary(
                    plan.getId(),
                    plan.getTitle(),
                    plan.getCategory(),
                    plan.getProgress() == null ? 0 : plan.getProgress(),
                    plan.getCreatedAt() == null ? null : plan.getCreatedAt().toLocalDate().toString(),
                    plan.getTargetDate() == null ? null : plan.getTargetDate().toString(),
                    studyMinutes,
                    Math.max(1, dayNumber)
            ));
        }
        skills.sort(Comparator
                .comparing((AchievementsDto.SkillSummary skill) -> skill.targetDate() == null ? LocalDate.MAX
                        : LocalDate.parse(skill.targetDate()))
                .thenComparing(AchievementsDto.SkillSummary::planId));
        return skills;
    }

    private List<AchievementsDto.TrendPoint> buildTrend(List<Task> completed, YearMonth currentMonth) {
        List<AchievementsDto.TrendPoint> trend = new ArrayList<>();
        for (int i = 5; i >= 0; i--) {
            YearMonth month = currentMonth.minusMonths(i);
            int minutes = 0;
            int count = 0;
            for (Task task : completed) {
                if (YearMonth.from(task.getCompletedAt()).equals(month)) {
                    minutes += LearningStats.studyMinutes(task);
                    count++;
                }
            }
            trend.add(new AchievementsDto.TrendPoint(month.toString(), month.format(SHORT_MONTH), minutes, count));
        }
        return trend;
    }

    private AchievementsDto.MonthHabit buildHabit(YearMonth currentMonth) {
        LocalDate start = currentMonth.atDay(1);
        LocalDate end = currentMonth.atEndOfMonth();
        List<HabitService.HabitPeriodStat> stats = habitService.statsBetween(start, end);
        int done = 0;
        int expected = 0;
        List<AchievementsDto.HabitStat> habits = new ArrayList<>();
        for (HabitService.HabitPeriodStat stat : stats) {
            done += stat.done();
            expected += stat.expected();
            habits.add(new AchievementsDto.HabitStat(
                    stat.id(), stat.name(), stat.color(), stat.icon(),
                    stat.done(), stat.expected(), stat.adherenceRate()));
        }
        double rate = expected == 0 ? 0 : Math.round(done * 1000.0 / expected) / 10.0;
        return new AchievementsDto.MonthHabit(
                currentMonth.format(MONTH_LABEL), done, expected, rate, habits);
    }

    private List<AchievementsDto.MonthArchive> buildMonths(List<Task> completed) {
        Map<YearMonth, List<Task>> byMonth = new TreeMap<>(Comparator.reverseOrder());
        for (Task task : completed) {
            byMonth.computeIfAbsent(YearMonth.from(task.getCompletedAt()), key -> new ArrayList<>()).add(task);
        }

        List<AchievementsDto.MonthArchive> months = new ArrayList<>();
        for (Map.Entry<YearMonth, List<Task>> entry : byMonth.entrySet()) {
            List<Task> monthTasks = entry.getValue();
            int studyMinutes = monthTasks.stream().mapToInt(LearningStats::studyMinutes).sum();

            Map<String, List<Task>> bySubject = new LinkedHashMap<>();
            for (Task task : monthTasks) {
                bySubject.computeIfAbsent(subjectOf(task), key -> new ArrayList<>()).add(task);
            }
            List<AchievementsDto.SubjectGroup> groups = new ArrayList<>();
            for (Map.Entry<String, List<Task>> subjectEntry : bySubject.entrySet()) {
                List<Task> subjectTasks = subjectEntry.getValue();
                groups.add(new AchievementsDto.SubjectGroup(
                        subjectEntry.getKey(),
                        subjectTasks.size(),
                        subjectTasks.stream().mapToInt(LearningStats::studyMinutes).sum(),
                        subjectTasks.stream().map(this::toItem).collect(Collectors.toList())
                ));
            }
            groups.sort(Comparator
                    .comparingInt((AchievementsDto.SubjectGroup group) -> group.items().size()).reversed()
                    .thenComparing(AchievementsDto.SubjectGroup::subject));

            months.add(new AchievementsDto.MonthArchive(
                    entry.getKey().toString(),
                    entry.getKey().format(MONTH_LABEL),
                    monthTasks.size(),
                    studyMinutes,
                    groups
            ));
        }
        return months;
    }

    private AchievementsDto.Item toItem(Task task) {
        return new AchievementsDto.Item(
                task.getId(),
                task.getName(),
                task.getType(),
                subjectOf(task),
                task.getActualMinutes(),
                task.getCompletedAt()
        );
    }

    private String subjectOf(Task task) {
        return task.getSubject() == null || task.getSubject().isBlank() ? "未分类" : task.getSubject();
    }
}
