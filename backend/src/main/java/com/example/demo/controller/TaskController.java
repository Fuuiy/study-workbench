package com.example.demo.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.demo.common.BusinessException;
import com.example.demo.common.ErrorCode;
import com.example.demo.common.Result;
import com.example.demo.common.UserContext;
import com.example.demo.common.Validation;
import com.example.demo.entity.Plan;
import com.example.demo.entity.Task;
import com.example.demo.mapper.PlanMapper;
import com.example.demo.mapper.TaskMapper;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/tasks")
public class TaskController {

    private final TaskMapper taskMapper;
    private final PlanMapper planMapper;

    public TaskController(TaskMapper taskMapper, PlanMapper planMapper) {
        this.taskMapper = taskMapper;
        this.planMapper = planMapper;
    }

    /**
     * view 取值：
     * today  - 只看计划日期 = 今天、未完成、未取消
     * week   - 计划日期落在本周，未取消
     * inbox  - 收集箱：还没有计划日期
     * overdue- 截止日期已过且未完成/未取消
     * all    - 全部（含已取消，用于看板历史）
     */
    @GetMapping
    public Result<List<Task>> list(@RequestParam(defaultValue = "all") String view) {
        String normalizedView = Validation.requireOneOf("view", view,
                "today", "week", "inbox", "overdue", "all");
        LocalDate today = LocalDate.now();
        LocalDate weekStart = today.with(DayOfWeek.MONDAY);
        LocalDate weekEnd = weekStart.plusDays(6);

        // 过滤条件下推到 SQL，命中 planned_date / due_date 索引；排序仍在内存里完成。
        LambdaQueryWrapper<Task> query = Wrappers.lambdaQuery(Task.class)
                .eq(Task::getUserId, UserContext.getUserId())
                .orderByDesc(Task::getId);
        switch (normalizedView) {
            case "today" -> query.notIn(Task::getStatus, "DONE", "CANCELLED")
                    .eq(Task::getPlannedDate, today);
            case "week" -> query.ne(Task::getStatus, "CANCELLED")
                    .between(Task::getPlannedDate, weekStart, weekEnd);
            case "inbox" -> query.ne(Task::getStatus, "CANCELLED").isNull(Task::getPlannedDate);
            case "overdue" -> query.notIn(Task::getStatus, "DONE", "CANCELLED")
                    .lt(Task::getDueDate, today);
            default -> {
                // all：保留全部历史（含已取消）
            }
        }

        List<Task> tasks = taskMapper.selectList(query)
                .stream()
                .peek(task -> task.setOverdue(isOverdue(task, today)))
                .filter(task -> matchesView(task, normalizedView, today, weekStart, weekEnd))
                .sorted(Comparator
                        .comparingInt((Task task) -> statusRank(task.getStatus()))
                        .thenComparing(task -> Boolean.TRUE.equals(task.getIsFocus()) ? 0 : 1)
                        .thenComparingInt(task -> priorityRank(task.getPriority()))
                        .thenComparing(task -> task.getPlannedDate() == null ? LocalDate.MAX : task.getPlannedDate())
                        .thenComparing(task -> task.getDueDate() == null ? LocalDate.MAX : task.getDueDate())
                        .thenComparing(Task::getId))
                .collect(Collectors.toList());
        return Result.ok(tasks);
    }

    @PostMapping
    public Result<Task> create(@RequestBody Task task) {
        normalize(task);
        task.setId(null);
        task.setUserId(UserContext.getUserId());
        task.setCreatedAt(LocalDateTime.now());
        task.setPostponedCount(0);
        applyCompletion(task);
        taskMapper.insert(task);
        return Result.ok(task);
    }

    @PutMapping("/{id}")
    public Result<Task> update(@PathVariable Long id, @RequestBody Task task) {
        Task existing = requireOwned(id);
        normalize(task);
        task.setId(id);
        task.setUserId(existing.getUserId());
        task.setCreatedAt(existing.getCreatedAt());
        task.setPostponedCount(existing.getPostponedCount() == null ? 0 : existing.getPostponedCount());
        applyCompletion(task);
        taskMapper.updateById(task);
        return Result.ok(task);
    }

    /**
     * 逾期任务顺延：改到指定计划日期（默认今天），并累计顺延次数。
     */
    @PostMapping("/{id}/postpone")
    public Result<Task> postpone(@PathVariable Long id, @RequestParam(required = false) String to) {
        Task task = requireOwned(id);
        LocalDate target;
        try {
            target = StringUtils.hasText(to) ? LocalDate.parse(to.trim()) : LocalDate.now();
        } catch (java.time.format.DateTimeParseException e) {
            throw new BusinessException(ErrorCode.POSTPONE_DATE_INVALID, "顺延日期格式应为 yyyy-MM-dd");
        }
        task.setPlannedDate(target);
        task.setPostponedCount((task.getPostponedCount() == null ? 0 : task.getPostponedCount()) + 1);
        if ("CANCELLED".equals(task.getStatus()) || "DONE".equals(task.getStatus())) {
            task.setStatus("TODO");
            task.setCompletedAt(null);
        }
        taskMapper.updateById(task);
        return Result.ok(task);
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        requireOwned(id);
        taskMapper.deleteById(id);
        return Result.ok(null);
    }

    private Task requireOwned(Long id) {
        Task task = taskMapper.selectById(id);
        if (task == null || !Objects.equals(task.getUserId(), UserContext.getUserId())) {
            throw new BusinessException(ErrorCode.TASK_NOT_FOUND, "任务不存在");
        }
        return task;
    }

    private boolean matchesView(Task task, String view, LocalDate today, LocalDate weekStart, LocalDate weekEnd) {
        boolean cancelled = "CANCELLED".equals(task.getStatus());
        boolean done = "DONE".equals(task.getStatus());
        return switch (view) {
            case "today" -> !cancelled && !done
                    && task.getPlannedDate() != null
                    && task.getPlannedDate().equals(today);
            case "week" -> !cancelled
                    && task.getPlannedDate() != null
                    && !task.getPlannedDate().isBefore(weekStart)
                    && !task.getPlannedDate().isAfter(weekEnd);
            case "inbox" -> !cancelled && task.getPlannedDate() == null;
            case "overdue" -> !cancelled && Boolean.TRUE.equals(task.getOverdue());
            default -> true;
        };
    }

    private boolean isOverdue(Task task, LocalDate today) {
        return task.getDueDate() != null
                && task.getDueDate().isBefore(today)
                && !"DONE".equals(task.getStatus())
                && !"CANCELLED".equals(task.getStatus());
    }

    private int priorityRank(String priority) {
        return switch (priority == null ? "" : priority) {
            case "HIGH" -> 0;
            case "LOW" -> 2;
            default -> 1;
        };
    }

    private int statusRank(String status) {
        return switch (status == null ? "" : status) {
            case "DOING" -> 0;
            case "TODO" -> 1;
            case "DONE" -> 2;
            case "CANCELLED" -> 3;
            default -> 4;
        };
    }

    private void normalize(Task task) {
        if (!StringUtils.hasText(task.getName())) {
            throw new BusinessException(ErrorCode.TASK_NAME_REQUIRED, "任务名称不能为空");
        }
        task.setName(task.getName().trim());
        Validation.requireMaxLength("任务名称", task.getName(), 128);

        task.setType(Validation.requireOneOf("任务类型", Validation.defaultIfBlank(task.getType(), "STUDY"),
                "STUDY", "PERSONAL", "HABIT", "MATERIAL"));
        task.setSubject(Validation.defaultIfBlank(task.getSubject(), "未分类"));
        Validation.requireMaxLength("学科/领域", task.getSubject(), 50);
        task.setTarget(Validation.trimToNull(task.getTarget()));
        Validation.requireMaxLength("关联目标", task.getTarget(), 128);
        task.setNotes(Validation.trimToNull(task.getNotes()));
        Validation.requireMaxLength("备注", task.getNotes(), 1000);

        task.setPriority(Validation.requireOneOf("优先级", Validation.defaultIfBlank(task.getPriority(), "MEDIUM"),
                "HIGH", "MEDIUM", "LOW"));
        task.setEnergy(Validation.requireOneOf("能量需求", Validation.defaultIfBlank(task.getEnergy(), "MEDIUM"),
                "LOW", "MEDIUM", "HIGH"));
        task.setStatus(Validation.requireOneOf("任务状态", Validation.defaultIfBlank(task.getStatus(), "TODO"),
                "TODO", "DOING", "DONE", "CANCELLED"));

        task.setEstimatedMinutes(task.getEstimatedMinutes() == null ? 25 : Math.max(0, task.getEstimatedMinutes()));
        task.setActualMinutes(task.getActualMinutes() == null ? 0 : Math.max(0, task.getActualMinutes()));
        task.setIsFocus(Boolean.TRUE.equals(task.getIsFocus()));

        if (task.getPlanId() != null) {
            Plan plan = planMapper.selectById(task.getPlanId());
            if (plan == null || !Objects.equals(plan.getUserId(), UserContext.getUserId())) {
                throw new BusinessException(ErrorCode.PLAN_REFERENCE_NOT_FOUND, "关联计划不存在");
            }
        }
    }

    private void applyCompletion(Task task) {
        if ("DONE".equals(task.getStatus())) {
            if (task.getCompletedAt() == null) {
                task.setCompletedAt(LocalDateTime.now());
            }
        } else {
            task.setCompletedAt(null);
        }
    }
}
