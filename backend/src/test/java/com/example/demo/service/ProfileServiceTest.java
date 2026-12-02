package com.example.demo.service;

import com.example.demo.dto.ProfileDto;
import com.example.demo.entity.AppUser;
import com.example.demo.entity.Task;
import com.example.demo.mapper.AppUserMapper;
import com.example.demo.mapper.TaskMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 个人资料聚合：累计学习时长只算学习类任务，完成任务数算全部已完成任务，连续天数只看学习日。
 */
@ExtendWith(MockitoExtension.class)
class ProfileServiceTest {

    @Mock
    private AppUserMapper userMapper;

    @Mock
    private TaskMapper taskMapper;

    private ProfileService profileService;

    private LocalDate today;

    @BeforeEach
    void setUp() {
        profileService = new ProfileService(userMapper, taskMapper);
        today = LocalDate.now();
    }

    @Test
    @DisplayName("汇总学习时长、完成任务数与连续学习天数")
    void buildAggregatesProfile() {
        AppUser user = user(1L, "owner", "小 A", true);
        Task studyToday = task("DONE", "STUDY", 60, today.atTime(9, 0));
        Task studyYesterday = task("DONE", "STUDY", 30, today.minusDays(1).atTime(20, 0));
        Task personalToday = task("DONE", "PERSONAL", 25, today.atTime(21, 0));
        Task todo = task("TODO", "STUDY", 0, null);
        Task legacyDoneWithoutTime = task("DONE", "STUDY", 40, null);

        when(userMapper.selectById(1L)).thenReturn(user);
        when(taskMapper.selectList(any())).thenReturn(
                List.of(studyToday, studyYesterday, personalToday, todo, legacyDoneWithoutTime));

        ProfileDto profile = profileService.build(1L);

        assertThat(profile.username()).isEqualTo("owner");
        assertThat(profile.displayName()).isEqualTo("小 A");
        assertThat(profile.isAdmin()).isTrue();
        assertThat(profile.createdAt()).isEqualTo(user.getCreatedAt());
        // 学习时长只汇总 STUDY 且已有完成时间的任务
        assertThat(profile.totalStudyMinutes()).isEqualTo(90);
        // 完成任务数包含个人计划；没有完成时间的旧数据不计入
        assertThat(profile.completedTasks()).isEqualTo(3);
        // 今天 + 昨天都有学习记录
        assertThat(profile.streakDays()).isEqualTo(2);
    }

    @Test
    @DisplayName("没有数据时统计均为 0")
    void buildWithNoTasks() {
        when(userMapper.selectById(1L)).thenReturn(user(1L, "owner", "Owner", false));
        when(taskMapper.selectList(any())).thenReturn(List.of());

        ProfileDto profile = profileService.build(1L);

        assertThat(profile.totalStudyMinutes()).isZero();
        assertThat(profile.completedTasks()).isZero();
        assertThat(profile.streakDays()).isZero();
    }

    @Test
    @DisplayName("账号不存在时抛出异常")
    void buildRejectsMissingUser() {
        when(userMapper.selectById(9L)).thenReturn(null);

        assertThatThrownBy(() -> profileService.build(9L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("账号不存在");
    }

    private AppUser user(long id, String username, String displayName, boolean admin) {
        AppUser user = new AppUser();
        user.setId(id);
        user.setUsername(username);
        user.setDisplayName(displayName);
        user.setIsAdmin(admin);
        user.setCreatedAt(LocalDateTime.now().minusDays(30));
        return user;
    }

    private Task task(String status, String type, int actualMinutes, LocalDateTime completedAt) {
        Task task = new Task();
        task.setName("任务");
        task.setStatus(status);
        task.setType(type);
        task.setActualMinutes(actualMinutes);
        task.setCompletedAt(completedAt);
        return task;
    }
}
