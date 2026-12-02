package com.example.demo.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.demo.common.Validation;
import com.example.demo.dto.PublicShareDto;
import com.example.demo.dto.ShareCreateRequest;
import com.example.demo.dto.ShareLinkDto;
import com.example.demo.entity.Plan;
import com.example.demo.common.BusinessException;
import com.example.demo.common.ErrorCode;
import com.example.demo.entity.ShareLink;
import com.example.demo.entity.Task;
import com.example.demo.mapper.PlanMapper;
import com.example.demo.mapper.ShareLinkMapper;
import com.example.demo.mapper.TaskMapper;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 学习成果分享：从计划 / 已完成任务 / 月度汇总生成快照，随机 token 公开只读，
 * 用户关闭后公开接口立即失效。
 */
@Service
public class ShareService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final DateTimeFormatter MONTH_TITLE = DateTimeFormatter.ofPattern("yyyy 年 M 月");

    private final ShareLinkMapper shareMapper;
    private final PlanMapper planMapper;
    private final TaskMapper taskMapper;

    public ShareService(ShareLinkMapper shareMapper, PlanMapper planMapper, TaskMapper taskMapper) {
        this.shareMapper = shareMapper;
        this.planMapper = planMapper;
        this.taskMapper = taskMapper;
    }

    public ShareLinkDto create(Long userId, ShareCreateRequest request) {
        String type = Validation.requireOneOf("分享类型", request == null ? null : request.type(),
                "SKILL", "RECORD", "MONTH");
        List<Task> tasks = taskMapper.selectList(Wrappers.lambdaQuery(Task.class)
                .eq(Task::getUserId, userId));

        ShareLink share = new ShareLink();
        share.setUserId(userId);
        share.setShareType(type);
        share.setActive(true);
        share.setStreakDays(LearningStats.streakDays(tasks));
        share.setCreatedAt(LocalDateTime.now());

        switch (type) {
            case "SKILL" -> fillSkill(share, request.planId(), tasks);
            case "RECORD" -> fillRecord(share, request.taskId());
            default -> fillMonth(share, request.month(), tasks);
        }

        share.setToken(newToken());
        shareMapper.insert(share);
        return toDto(share);
    }

    public List<ShareLinkDto> list(Long userId) {
        return shareMapper.selectList(Wrappers.lambdaQuery(ShareLink.class)
                        .eq(ShareLink::getUserId, userId)
                        .orderByDesc(ShareLink::getId))
                .stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    public ShareLinkDto close(Long userId, Long id) {
        ShareLink share = shareMapper.selectById(id);
        if (share == null || !Objects.equals(share.getUserId(), userId)) {
            throw new BusinessException(ErrorCode.SHARE_NOT_FOUND, "分享不存在");
        }
        share.setActive(false);
        shareMapper.updateById(share);
        return toDto(share);
    }

    public PublicShareDto publicView(String token) {
        if (token == null || token.isBlank()) {
            throw new BusinessException(ErrorCode.SHARE_LINK_INVALID, "分享链接不正确");
        }
        ShareLink share = shareMapper.selectOne(Wrappers.lambdaQuery(ShareLink.class)
                .eq(ShareLink::getToken, token.trim())
                .last("LIMIT 1"));
        if (share == null || !Boolean.TRUE.equals(share.getActive())) {
            throw new BusinessException(ErrorCode.SHARE_LINK_INVALID, "分享已关闭或不存在");
        }
        return new PublicShareDto(
                share.getShareType(),
                share.getTitle(),
                share.getSubject(),
                share.getDurationMinutes() == null ? 0 : share.getDurationMinutes(),
                share.getShareDate(),
                share.getDayNumber(),
                share.getCompletedTasks(),
                share.getStreakDays() == null ? 0 : share.getStreakDays(),
                share.getCreatedAt()
        );
    }

    private void fillSkill(ShareLink share, Long planId, List<Task> tasks) {
        if (planId == null) {
            throw new BusinessException(ErrorCode.SHARE_PLAN_INVALID, "请选择正在学习的技能");
        }
        Plan plan = planMapper.selectById(planId);
        if (plan == null || !Objects.equals(plan.getUserId(), share.getUserId())) {
            throw new BusinessException(ErrorCode.SHARE_PLAN_INVALID, "学习计划不存在");
        }
        if (!"STUDY".equals(plan.getKind()) || !"ACTIVE".equals(plan.getStatus())) {
            throw new BusinessException(ErrorCode.SHARE_PLAN_INVALID, "只有进行中的学习计划可以分享");
        }
        int studyMinutes = tasks.stream()
                .filter(LearningStats::isCompleted)
                .filter(task -> planId.equals(task.getPlanId()))
                .mapToInt(LearningStats::studyMinutes)
                .sum();
        LocalDate startDate = plan.getCreatedAt() == null ? LocalDate.now() : plan.getCreatedAt().toLocalDate();
        int dayNumber = (int) ChronoUnit.DAYS.between(startDate, LocalDate.now()) + 1;

        share.setTitle(plan.getTitle());
        share.setSubject(plan.getCategory());
        share.setDurationMinutes(studyMinutes);
        share.setShareDate(startDate.toString());
        share.setDayNumber(Math.max(1, dayNumber));
        share.setCompletedTasks(null);
    }

    private void fillRecord(ShareLink share, Long taskId) {
        if (taskId == null) {
            throw new BusinessException(ErrorCode.SHARE_RECORD_INVALID, "请选择要分享的学习记录");
        }
        Task task = taskMapper.selectById(taskId);
        if (task == null || !Objects.equals(task.getUserId(), share.getUserId())) {
            throw new BusinessException(ErrorCode.SHARE_RECORD_INVALID, "学习记录不存在");
        }
        if (!"DONE".equals(task.getStatus()) || task.getCompletedAt() == null) {
            throw new BusinessException(ErrorCode.SHARE_RECORD_INVALID, "只有已完成的任务可以分享");
        }
        share.setTitle(task.getName());
        share.setSubject(task.getSubject() == null || task.getSubject().isBlank() ? "未分类" : task.getSubject());
        share.setDurationMinutes(LearningStats.actualMinutes(task));
        share.setShareDate(task.getCompletedAt().toLocalDate().toString());
        share.setDayNumber(null);
        share.setCompletedTasks(null);
    }

    private void fillMonth(ShareLink share, String month, List<Task> tasks) {
        YearMonth yearMonth;
        try {
            yearMonth = YearMonth.parse(month == null ? "" : month.trim());
        } catch (DateTimeParseException e) {
            throw new BusinessException(ErrorCode.SHARE_MONTH_FORMAT_INVALID, "月份格式应为 yyyy-MM");
        }
        List<Task> monthTasks = tasks.stream()
                .filter(LearningStats::isCompleted)
                .filter(task -> YearMonth.from(task.getCompletedAt()).equals(yearMonth))
                .collect(Collectors.toList());
        if (monthTasks.isEmpty()) {
            throw new BusinessException(ErrorCode.SHARE_MONTH_EMPTY, "该月份还没有已完成的学习记录");
        }
        share.setTitle(yearMonth.format(MONTH_TITLE) + "学习成果");
        share.setSubject(topSubject(monthTasks));
        share.setDurationMinutes(monthTasks.stream().mapToInt(LearningStats::studyMinutes).sum());
        share.setShareDate(yearMonth.toString());
        share.setDayNumber(null);
        share.setCompletedTasks(monthTasks.size());
    }

    private String topSubject(List<Task> tasks) {
        Map<String, Integer> minutes = new LinkedHashMap<>();
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (Task task : tasks) {
            String subject = task.getSubject() == null || task.getSubject().isBlank() ? "未分类" : task.getSubject();
            minutes.merge(subject, LearningStats.studyMinutes(task), Integer::sum);
            counts.merge(subject, 1, Integer::sum);
        }
        String best = "综合学习";
        int bestMinutes = -1;
        int bestCount = -1;
        for (Map.Entry<String, Integer> entry : minutes.entrySet()) {
            int count = counts.getOrDefault(entry.getKey(), 0);
            if (entry.getValue() > bestMinutes
                    || (entry.getValue().equals(bestMinutes) && count > bestCount)) {
                best = entry.getKey();
                bestMinutes = entry.getValue();
                bestCount = count;
            }
        }
        return best;
    }

    private String newToken() {
        for (int attempt = 0; attempt < 5; attempt++) {
            byte[] raw = new byte[24];
            RANDOM.nextBytes(raw);
            String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
            if (shareMapper.selectCount(Wrappers.lambdaQuery(ShareLink.class)
                    .eq(ShareLink::getToken, token)) == 0) {
                return token;
            }
        }
        throw new IllegalStateException("生成分享链接失败，请重试");
    }

    private ShareLinkDto toDto(ShareLink share) {
        return new ShareLinkDto(
                share.getId(),
                share.getToken(),
                share.getShareType(),
                share.getTitle(),
                share.getSubject(),
                share.getDurationMinutes() == null ? 0 : share.getDurationMinutes(),
                share.getShareDate(),
                share.getDayNumber(),
                share.getCompletedTasks(),
                share.getStreakDays() == null ? 0 : share.getStreakDays(),
                Boolean.TRUE.equals(share.getActive()),
                share.getCreatedAt()
        );
    }
}
