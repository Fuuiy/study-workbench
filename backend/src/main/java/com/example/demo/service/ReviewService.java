package com.example.demo.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.demo.common.UserContext;
import com.example.demo.common.Validation;
import com.example.demo.dto.ReviewSummaryDto;
import com.example.demo.common.BusinessException;
import com.example.demo.common.ErrorCode;
import com.example.demo.entity.Review;
import com.example.demo.entity.Task;
import com.example.demo.mapper.ReviewMapper;
import com.example.demo.mapper.TaskMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
public class ReviewService {

    private final ReviewMapper reviewMapper;
    private final TaskMapper taskMapper;
    private final HabitService habitService;

    public ReviewService(ReviewMapper reviewMapper,
                         TaskMapper taskMapper,
                         HabitService habitService) {
        this.reviewMapper = reviewMapper;
        this.taskMapper = taskMapper;
        this.habitService = habitService;
    }

    public List<Review> list(String type) {
        if (StringUtils.hasText(type)) {
            type = Validation.requireOneOf("type", type.trim(), "DAY", "WEEK", "MONTH");
        }
        return reviewMapper.selectList(Wrappers.lambdaQuery(Review.class)
                .eq(Review::getUserId, UserContext.getUserId())
                .eq(StringUtils.hasText(type), Review::getType, type)
                .orderByDesc(Review::getPeriodStart)
                .orderByDesc(Review::getId));
    }

    /**
     * 同一类型 + 同一周期只保留一条：存在则更新。
     */
    public Review save(Review review) {
        normalizePeriod(review);
        LocalDateTime now = LocalDateTime.now();
        Long userId = UserContext.getUserId();
        Review existing = findByPeriod(userId, review);
        if (existing == null) {
            review.setId(null);
            review.setUserId(userId);
            review.setCreatedAt(now);
            review.setUpdatedAt(now);
            try {
                reviewMapper.insert(review);
            } catch (DuplicateKeyException e) {
                // 并发保存同一周期：另一请求已插入，改为更新该记录，避免把唯一键冲突暴露成 500
                Review concurrent = findByPeriod(userId, review);
                if (concurrent == null) {
                    throw new BusinessException(ErrorCode.REVIEW_PERIOD_CONFLICT, "复盘保存失败，请稍后重试");
                }
                review.setId(concurrent.getId());
                review.setUserId(concurrent.getUserId());
                review.setCreatedAt(concurrent.getCreatedAt());
                review.setUpdatedAt(now);
                reviewMapper.updateById(review);
            }
        } else {
            review.setId(existing.getId());
            review.setUserId(existing.getUserId());
            review.setCreatedAt(existing.getCreatedAt());
            review.setUpdatedAt(now);
            reviewMapper.updateById(review);
        }
        return review;
    }

    private Review findByPeriod(Long userId, Review review) {
        return reviewMapper.selectOne(Wrappers.lambdaQuery(Review.class)
                .eq(Review::getUserId, userId)
                .eq(Review::getType, review.getType())
                .eq(Review::getPeriodStart, review.getPeriodStart())
                .last("LIMIT 1"));
    }

    public Review update(Long id, Review review) {
        Review existing = reviewMapper.selectById(id);
        if (existing == null || !Objects.equals(existing.getUserId(), UserContext.getUserId())) {
            throw new BusinessException(ErrorCode.REVIEW_NOT_FOUND, "复盘不存在");
        }
        normalizePeriod(review);
        review.setId(id);
        review.setUserId(existing.getUserId());
        review.setCreatedAt(existing.getCreatedAt());
        review.setUpdatedAt(LocalDateTime.now());
        try {
            reviewMapper.updateById(review);
        } catch (DuplicateKeyException e) {
            // 改到另一条复盘已占用的周期：返回可读错误，避免把唯一键冲突暴露成 500
            throw new BusinessException(ErrorCode.REVIEW_PERIOD_CONFLICT, "该周期已有复盘，请直接编辑已有记录");
        }
        return review;
    }

    public void delete(Long id) {
        Review existing = reviewMapper.selectById(id);
        if (existing == null || !Objects.equals(existing.getUserId(), UserContext.getUserId())) {
            throw new BusinessException(ErrorCode.REVIEW_NOT_FOUND, "复盘不存在");
        }
        reviewMapper.deleteById(id);
    }

    public ReviewSummaryDto summary(String type, LocalDate date) {
        String normalizedType = StringUtils.hasText(type) ? type.trim() : "DAY";
        Validation.requireOneOf("type", normalizedType, "DAY", "WEEK", "MONTH");
        LocalDate anchor = date == null ? LocalDate.now() : date;
        LocalDate start;
        LocalDate end;
        switch (normalizedType) {
            case "WEEK" -> {
                start = anchor.with(DayOfWeek.MONDAY);
                end = start.plusDays(6);
            }
            case "MONTH" -> {
                start = anchor.withDayOfMonth(1);
                end = anchor.withDayOfMonth(anchor.lengthOfMonth());
            }
            default -> {
                start = anchor;
                end = anchor;
            }
        }

        List<Task> tasks = taskMapper.selectList(Wrappers.lambdaQuery(Task.class)
                .eq(Task::getUserId, UserContext.getUserId()));
        int planned = 0;
        int completed = 0;
        int studyMinutes = 0;
        int cancelled = 0;
        LocalDate today = LocalDate.now();
        int overdue = 0;

        for (Task task : tasks) {
            boolean taskCancelled = "CANCELLED".equals(task.getStatus());
            boolean taskDone = "DONE".equals(task.getStatus());

            // 取消单列：只统计周期内的取消任务（计划日/截止日/创建日任一落入周期）
            if (taskCancelled && matchesPeriod(task, start, end)) {
                cancelled++;
            }
            if (task.getPlannedDate() != null
                    && !task.getPlannedDate().isBefore(start)
                    && !task.getPlannedDate().isAfter(end)
                    && !taskCancelled) {
                planned++;
                if (taskDone) {
                    completed++;
                }
            }
            if (isStudyTask(task)
                    && task.getCompletedAt() != null
                    && !task.getCompletedAt().toLocalDate().isBefore(start)
                    && !task.getCompletedAt().toLocalDate().isAfter(end)) {
                studyMinutes += task.getActualMinutes() == null ? 0 : task.getActualMinutes();
            }
            // 逾期：截至今天仍未完成，且到期日不晚于周期结束（周期前遗留的逾期也计入）
            if (task.getDueDate() != null
                    && task.getDueDate().isBefore(today)
                    && !task.getDueDate().isAfter(end)
                    && !taskDone && !taskCancelled) {
                overdue++;
            }
        }

        // 日/周/月统一走同一套周期口径，范围由上面的 start/end 决定
        HabitService.Adherence adherence = habitService.adherenceBetween(start, end);
        int habitDone = adherence.done();
        int habitExpected = adherence.expected();

        return new ReviewSummaryDto(normalizedType, start, end, planned, completed,
                studyMinutes, habitDone, habitExpected, overdue, cancelled);
    }

    /**
     * 学习时长只统计学习类任务；type 为空按默认 STUDY 处理，与指标页口径一致。
     */
    private boolean isStudyTask(Task task) {
        return task.getType() == null || "STUDY".equals(task.getType());
    }

    /**
     * 任务是否属于该周期：优先计划日，其次截止日，最后创建日。
     */
    private boolean matchesPeriod(Task task, LocalDate start, LocalDate end) {
        LocalDate reference = task.getPlannedDate() != null ? task.getPlannedDate()
                : task.getDueDate() != null ? task.getDueDate()
                : task.getCreatedAt() == null ? null : task.getCreatedAt().toLocalDate();
        return reference != null && !reference.isBefore(start) && !reference.isAfter(end);
    }

    private void normalizePeriod(Review review) {
        if (!StringUtils.hasText(review.getType())) {
            throw new BusinessException(ErrorCode.REVIEW_TYPE_REQUIRED, "复盘类型不能为空");
        }
        String type = Validation.requireOneOf("复盘类型", review.getType().trim(), "DAY", "WEEK", "MONTH");
        review.setType(type);

        Validation.requireMaxLength("收获/进展", review.getWins(), 1000);
        Validation.requireMaxLength("卡点/阻碍", review.getBlockers(), 1000);
        Validation.requireMaxLength("下一步重点", review.getNextFocus(), 1000);
        Validation.requireMaxLength("自由补充", review.getContent(), 1000);

        LocalDate anchor = review.getPeriodStart() == null ? LocalDate.now() : review.getPeriodStart();
        switch (type) {
            case "WEEK" -> {
                review.setPeriodStart(anchor.with(DayOfWeek.MONDAY));
                review.setPeriodEnd(anchor.with(DayOfWeek.MONDAY).plusDays(6));
            }
            case "MONTH" -> {
                review.setPeriodStart(anchor.withDayOfMonth(1));
                review.setPeriodEnd(anchor.withDayOfMonth(anchor.lengthOfMonth()));
            }
            default -> {
                review.setPeriodStart(anchor);
                review.setPeriodEnd(anchor);
            }
        }
        if (review.getMood() != null) {
            review.setMood(Math.max(1, Math.min(5, review.getMood())));
        }
        if (review.getEnergy() != null) {
            review.setEnergy(Math.max(1, Math.min(5, review.getEnergy())));
        }
    }
}
