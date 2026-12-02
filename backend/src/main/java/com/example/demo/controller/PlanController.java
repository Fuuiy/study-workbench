package com.example.demo.controller;

import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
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

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@RestController
@RequestMapping("/plans")
public class PlanController {

    private final PlanMapper planMapper;
    private final TaskMapper taskMapper;

    public PlanController(PlanMapper planMapper, TaskMapper taskMapper) {
        this.planMapper = planMapper;
        this.taskMapper = taskMapper;
    }

    @GetMapping
    public Result<List<Plan>> list(@RequestParam(required = false) String kind) {
        if (StringUtils.hasText(kind)) {
            kind = Validation.requireOneOf("kind", kind.trim(), "STUDY", "PERSONAL");
        }
        return Result.ok(planMapper.selectList(Wrappers.lambdaQuery(Plan.class)
                .eq(Plan::getUserId, UserContext.getUserId())
                .eq(StringUtils.hasText(kind), Plan::getKind, kind)
                .orderByAsc(Plan::getStatus)
                .orderByAsc(Plan::getTargetDate)
                .orderByDesc(Plan::getId)));
    }

    @PostMapping
    public Result<Plan> create(@RequestBody Plan plan) {
        normalize(plan);
        plan.setId(null);
        plan.setUserId(UserContext.getUserId());
        LocalDateTime now = LocalDateTime.now();
        plan.setCreatedAt(now);
        plan.setUpdatedAt(now);
        planMapper.insert(plan);
        return Result.ok(plan);
    }

    @PutMapping("/{id}")
    public Result<Plan> update(@PathVariable Long id, @RequestBody Plan plan) {
        Plan existing = planMapper.selectById(id);
        if (existing == null || !Objects.equals(existing.getUserId(), UserContext.getUserId())) {
            throw new BusinessException(ErrorCode.PLAN_NOT_FOUND, "计划不存在");
        }
        normalize(plan);
        plan.setId(id);
        plan.setUserId(existing.getUserId());
        plan.setCreatedAt(existing.getCreatedAt());
        plan.setUpdatedAt(LocalDateTime.now());
        planMapper.updateById(plan);
        return Result.ok(plan);
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        Plan existing = planMapper.selectById(id);
        if (existing == null || !Objects.equals(existing.getUserId(), UserContext.getUserId())) {
            throw new BusinessException(ErrorCode.PLAN_NOT_FOUND, "计划不存在");
        }
        planMapper.deleteById(id);
        // 解除任务与已删除计划的关联，避免出现悬空引用（只处理当前用户的任务）
        taskMapper.update(null, new UpdateWrapper<Task>()
                .eq("user_id", UserContext.getUserId())
                .eq("plan_id", id)
                .set("plan_id", null));
        return Result.ok(null);
    }

    private void normalize(Plan plan) {
        if (!StringUtils.hasText(plan.getTitle())) {
            throw new BusinessException(ErrorCode.PLAN_TITLE_REQUIRED, "计划标题不能为空");
        }
        plan.setTitle(plan.getTitle().trim());
        Validation.requireMaxLength("计划标题", plan.getTitle(), 128);
        plan.setDescription(Validation.trimToNull(plan.getDescription()));
        Validation.requireMaxLength("计划描述", plan.getDescription(), 1000);

        plan.setKind(Validation.requireOneOf("计划类型", Validation.defaultIfBlank(plan.getKind(), "STUDY"),
                "STUDY", "PERSONAL"));
        plan.setCategory(Validation.defaultIfBlank(plan.getCategory(), "OTHER"));
        Validation.requireMaxLength("计划分类", plan.getCategory(), 32);
        plan.setStatus(Validation.requireOneOf("计划状态", Validation.defaultIfBlank(plan.getStatus(), "ACTIVE"),
                "ACTIVE", "PAUSED", "DONE"));

        if (plan.getWeeklyHours() != null && plan.getWeeklyHours().signum() < 0) {
            throw new BusinessException(ErrorCode.WEEKLY_HOURS_NEGATIVE, "每周投入小时不能为负数");
        }
        int progress = plan.getProgress() == null ? 0 : plan.getProgress();
        plan.setProgress(Math.max(0, Math.min(100, progress)));
    }
}
