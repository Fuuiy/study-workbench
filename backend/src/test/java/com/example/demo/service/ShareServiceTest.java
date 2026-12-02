package com.example.demo.service;

import com.example.demo.dto.PublicShareDto;
import com.example.demo.dto.ShareCreateRequest;
import com.example.demo.dto.ShareLinkDto;
import com.example.demo.entity.Plan;
import com.example.demo.entity.ShareLink;
import com.example.demo.entity.Task;
import com.example.demo.mapper.PlanMapper;
import com.example.demo.mapper.ShareLinkMapper;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 分享链接：三种快照内容、随机 token、关闭失效与公开只读接口。
 */
@ExtendWith(MockitoExtension.class)
class ShareServiceTest {

    @Mock
    private ShareLinkMapper shareMapper;

    @Mock
    private PlanMapper planMapper;

    @Mock
    private TaskMapper taskMapper;

    private ShareService shareService;

    private LocalDate today;

    @BeforeEach
    void setUp() {
        shareService = new ShareService(shareMapper, planMapper, taskMapper);
        today = LocalDate.now();
    }

    @Test
    @DisplayName("分享正在学习的技能：带已学时长与第几天")
    void createSkillShare() {
        Task done = task(1L, "已完成学习", "STUDY", "编程", 45, today.atTime(9, 0), 10L);
        when(taskMapper.selectList(any())).thenReturn(List.of(done));
        when(planMapper.selectById(10L)).thenReturn(plan(10L, "TypeScript 类型体操", "编程", today.minusDays(4)));
        when(shareMapper.selectCount(any())).thenReturn(0L);
        when(shareMapper.insert(any(ShareLink.class))).thenAnswer(invocation -> {
            ShareLink share = invocation.getArgument(0);
            share.setId(100L);
            return 1;
        });

        ShareLinkDto share = shareService.create(1L, new ShareCreateRequest("SKILL", 10L, null, null));

        assertThat(share.id()).isEqualTo(100L);
        assertThat(share.token()).isNotBlank();
        assertThat(share.type()).isEqualTo("SKILL");
        assertThat(share.title()).isEqualTo("TypeScript 类型体操");
        assertThat(share.subject()).isEqualTo("编程");
        assertThat(share.durationMinutes()).isEqualTo(45);
        assertThat(share.dayNumber()).isEqualTo(5);
        assertThat(share.streakDays()).isEqualTo(1);
        assertThat(share.active()).isTrue();
    }

    @Test
    @DisplayName("分享单条已完成学习记录")
    void createRecordShare() {
        Task done = task(5L, "精读第二章", "STUDY", "阅读", 30, today.atTime(20, 0), null);
        when(taskMapper.selectList(any())).thenReturn(List.of(done));
        when(taskMapper.selectById(5L)).thenReturn(done);
        when(shareMapper.selectCount(any())).thenReturn(0L);
        when(shareMapper.insert(any(ShareLink.class))).thenReturn(1);

        ShareLinkDto share = shareService.create(1L, new ShareCreateRequest("RECORD", null, 5L, null));

        assertThat(share.title()).isEqualTo("精读第二章");
        assertThat(share.subject()).isEqualTo("阅读");
        assertThat(share.durationMinutes()).isEqualTo(30);
        assertThat(share.shareDate()).isEqualTo(today.toString());
        assertThat(share.completedTasks()).isNull();
    }

    @Test
    @DisplayName("分享月度汇总：只统计当月已完成任务")
    void createMonthShare() {
        YearMonth month = YearMonth.from(today);
        Task study = task(1L, "学习", "STUDY", "阅读", 60, today.atTime(9, 0), null);
        Task personal = task(2L, "生活", "PERSONAL", "生活", 20, today.atTime(8, 0), null);
        when(taskMapper.selectList(any())).thenReturn(List.of(study, personal));
        when(shareMapper.selectCount(any())).thenReturn(0L);
        when(shareMapper.insert(any(ShareLink.class))).thenReturn(1);

        ShareLinkDto share = shareService.create(1L, new ShareCreateRequest("MONTH", null, null, month.toString()));

        assertThat(share.title()).contains("学习成果");
        assertThat(share.subject()).isEqualTo("阅读");
        assertThat(share.durationMinutes()).isEqualTo(60);
        assertThat(share.completedTasks()).isEqualTo(2);
        assertThat(share.shareDate()).isEqualTo(month.toString());
    }

    @Test
    @DisplayName("关闭分享后公开访问失效")
    void closeShareAndRejectPublicView() {
        ShareLink share = share(7L, 1L, "token-1", true);
        when(shareMapper.selectById(7L)).thenReturn(share);

        ShareLinkDto closed = shareService.close(1L, 7L);

        assertThat(closed.active()).isFalse();
        verify(shareMapper).updateById(share);

        when(shareMapper.selectOne(any())).thenReturn(share);
        assertThatThrownBy(() -> shareService.publicView("token-1"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("分享已关闭或不存在");
    }

    @Test
    @DisplayName("公开访问只返回这一条快照内容")
    void publicViewReturnsSnapshot() {
        ShareLink share = share(7L, 1L, "token-1", true);
        share.setShareType("RECORD");
        share.setTitle("精读第二章");
        share.setSubject("阅读");
        share.setDurationMinutes(30);
        share.setShareDate(today.toString());
        share.setStreakDays(3);
        when(shareMapper.selectOne(any())).thenReturn(share);

        PublicShareDto view = shareService.publicView("token-1");

        assertThat(view.title()).isEqualTo("精读第二章");
        assertThat(view.subject()).isEqualTo("阅读");
        assertThat(view.durationMinutes()).isEqualTo(30);
        assertThat(view.streakDays()).isEqualTo(3);
    }

    @Test
    @DisplayName("不能关闭其他账号的分享")
    void closeRejectsOtherUser() {
        when(shareMapper.selectById(7L)).thenReturn(share(7L, 2L, "token-1", true));

        assertThatThrownBy(() -> shareService.close(1L, 7L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("分享不存在");
    }

    private Task task(long id, String name, String type, String subject, int actualMinutes,
                      LocalDateTime completedAt, Long planId) {
        Task task = new Task();
        task.setId(id);
        task.setUserId(1L);
        task.setName(name);
        task.setType(type);
        task.setSubject(subject);
        task.setActualMinutes(actualMinutes);
        task.setStatus("DONE");
        task.setCompletedAt(completedAt);
        task.setPlanId(planId);
        return task;
    }

    private Plan plan(long id, String title, String category, LocalDate createdAt) {
        Plan plan = new Plan();
        plan.setId(id);
        plan.setUserId(1L);
        plan.setKind("STUDY");
        plan.setStatus("ACTIVE");
        plan.setTitle(title);
        plan.setCategory(category);
        plan.setCreatedAt(createdAt.atStartOfDay());
        return plan;
    }

    private ShareLink share(long id, long userId, String token, boolean active) {
        ShareLink share = new ShareLink();
        share.setId(id);
        share.setUserId(userId);
        share.setToken(token);
        share.setShareType("SKILL");
        share.setTitle("技能");
        share.setSubject("编程");
        share.setDurationMinutes(60);
        share.setShareDate(today.minusDays(4).toString());
        share.setDayNumber(5);
        share.setStreakDays(3);
        share.setActive(active);
        share.setCreatedAt(LocalDateTime.now());
        return share;
    }
}
