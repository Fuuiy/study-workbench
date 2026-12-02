package com.example.demo.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.demo.dto.ProfileDto;
import com.example.demo.common.BusinessException;
import com.example.demo.common.ErrorCode;
import com.example.demo.entity.AppUser;
import com.example.demo.entity.Task;
import com.example.demo.mapper.AppUserMapper;
import com.example.demo.mapper.TaskMapper;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ProfileService {

    private final AppUserMapper userMapper;
    private final TaskMapper taskMapper;

    public ProfileService(AppUserMapper userMapper, TaskMapper taskMapper) {
        this.userMapper = userMapper;
        this.taskMapper = taskMapper;
    }

    public ProfileDto build(Long userId) {
        AppUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.ACCOUNT_NOT_FOUND, "账号不存在");
        }
        List<Task> tasks = taskMapper.selectList(Wrappers.lambdaQuery(Task.class)
                .eq(Task::getUserId, userId));

        int totalStudyMinutes = 0;
        int completedTasks = 0;
        for (Task task : tasks) {
            if (LearningStats.isCompleted(task)) {
                completedTasks++;
                totalStudyMinutes += LearningStats.studyMinutes(task);
            }
        }

        return new ProfileDto(
                user.getId(),
                user.getUsername(),
                user.getDisplayName(),
                Boolean.TRUE.equals(user.getIsAdmin()),
                user.getCreatedAt(),
                totalStudyMinutes,
                completedTasks,
                LearningStats.streakDays(tasks)
        );
    }
}
