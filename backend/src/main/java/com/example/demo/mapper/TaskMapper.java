package com.example.demo.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.demo.entity.Task;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface TaskMapper extends BaseMapper<Task> {

    /**
     * 一次 SQL 算出指标所需的全部标量，口径与原内存聚合实现逐条一致：
     * 学习类任务（type 为空按 STUDY）、取消任务排除、到期分母只到 dueLimit、顺延只累加大于 0 的次数。
     */
    @Select("""
            SELECT
                COALESCE(SUM(CASE WHEN completed_at IS NOT NULL AND (type IS NULL OR type = 'STUDY')
                    AND DATE(completed_at) = #{today}
                    THEN COALESCE(actual_minutes, 0) ELSE 0 END), 0) AS todayStudy,
                COALESCE(SUM(CASE WHEN completed_at IS NOT NULL AND (type IS NULL OR type = 'STUDY')
                    AND DATE(completed_at) BETWEEN #{weekStart} AND #{weekEnd}
                    THEN COALESCE(actual_minutes, 0) ELSE 0 END), 0) AS weekStudy,
                COALESCE(SUM(CASE WHEN completed_at IS NOT NULL AND (type IS NULL OR type = 'STUDY')
                    AND DATE(completed_at) BETWEEN #{lastWeekStart} AND #{lastWeekEnd}
                    THEN COALESCE(actual_minutes, 0) ELSE 0 END), 0) AS lastWeekStudy,
                COALESCE(SUM(CASE WHEN completed_at IS NOT NULL
                    AND DATE(completed_at) BETWEEN #{weekStart} AND #{weekEnd}
                    THEN COALESCE(estimated_minutes, 0) ELSE 0 END), 0) AS deviationEstimated,
                COALESCE(SUM(CASE WHEN completed_at IS NOT NULL
                    AND DATE(completed_at) BETWEEN #{weekStart} AND #{weekEnd}
                    THEN COALESCE(actual_minutes, 0) ELSE 0 END), 0) AS deviationActual,
                COALESCE(SUM(CASE WHEN COALESCE(status, '') <> 'CANCELLED'
                    AND due_date IS NOT NULL AND due_date BETWEEN #{weekStart} AND #{dueLimit}
                    THEN 1 ELSE 0 END), 0) AS dueCount,
                COALESCE(SUM(CASE WHEN COALESCE(status, '') <> 'CANCELLED'
                    AND due_date IS NOT NULL AND due_date BETWEEN #{weekStart} AND #{dueLimit}
                    AND status = 'DONE'
                    THEN 1 ELSE 0 END), 0) AS dueDone,
                COALESCE(SUM(CASE WHEN COALESCE(status, '') <> 'CANCELLED'
                    AND planned_date IS NOT NULL AND planned_date BETWEEN #{weekStart} AND #{weekEnd}
                    THEN 1 ELSE 0 END), 0) AS plannedCount,
                COALESCE(SUM(CASE WHEN COALESCE(status, '') <> 'CANCELLED'
                    AND planned_date IS NOT NULL AND planned_date BETWEEN #{weekStart} AND #{weekEnd}
                    AND status = 'DONE'
                    THEN 1 ELSE 0 END), 0) AS plannedDone,
                COALESCE(SUM(CASE WHEN COALESCE(status, '') <> 'CANCELLED'
                    AND planned_date IS NOT NULL AND planned_date BETWEEN #{weekStart} AND #{weekEnd}
                    THEN COALESCE(estimated_minutes, 0) ELSE 0 END), 0) AS plannedEstimated,
                COALESCE(SUM(CASE WHEN COALESCE(status, '') <> 'CANCELLED'
                    AND planned_date IS NOT NULL AND planned_date BETWEEN #{weekStart} AND #{weekEnd}
                    THEN COALESCE(actual_minutes, 0) ELSE 0 END), 0) AS plannedActual,
                COALESCE(SUM(CASE WHEN COALESCE(status, '') <> 'CANCELLED'
                    AND COALESCE(status, '') <> 'DONE'
                    THEN 1 ELSE 0 END), 0) AS active,
                COALESCE(SUM(CASE WHEN COALESCE(status, '') <> 'CANCELLED'
                    AND COALESCE(status, '') <> 'DONE'
                    AND due_date IS NOT NULL AND due_date < #{today}
                    THEN 1 ELSE 0 END), 0) AS overdue,
                COALESCE(SUM(CASE WHEN postponed_count > 0 THEN postponed_count ELSE 0 END), 0) AS postponed
            FROM task
            WHERE user_id = #{userId}
            """)
    TaskMetricsRow selectMetrics(@Param("userId") Long userId,
                                 @Param("today") LocalDate today,
                                 @Param("weekStart") LocalDate weekStart,
                                 @Param("weekEnd") LocalDate weekEnd,
                                 @Param("lastWeekStart") LocalDate lastWeekStart,
                                 @Param("lastWeekEnd") LocalDate lastWeekEnd,
                                 @Param("dueLimit") LocalDate dueLimit);

    /**
     * 近 N 天每日学习时长：只统计学习类已完成任务，按完成日期分组。
     */
    @Select("""
            SELECT DATE_FORMAT(completed_at, '%Y-%m-%d') AS day,
                   COALESCE(SUM(COALESCE(actual_minutes, 0)), 0) AS minutes
            FROM task
            WHERE user_id = #{userId}
              AND completed_at IS NOT NULL
              AND (type IS NULL OR type = 'STUDY')
              AND DATE(completed_at) BETWEEN #{startDate} AND #{endDate}
            GROUP BY DATE_FORMAT(completed_at, '%Y-%m-%d')
            """)
    List<DailyMinutesRow> selectDailyStudyMinutes(@Param("userId") Long userId,
                                                  @Param("startDate") LocalDate startDate,
                                                  @Param("endDate") LocalDate endDate);

    /**
     * 看板「今日任务」：未完成/未取消、计划日为今天，按重点、优先级、id 排序，最多 limit 条。
     */
    @Select("""
            SELECT *
            FROM task
            WHERE user_id = #{userId}
              AND COALESCE(status, '') NOT IN ('DONE', 'CANCELLED')
              AND planned_date = #{today}
            ORDER BY CASE WHEN is_focus = 1 THEN 0 ELSE 1 END,
                     CASE priority WHEN 'HIGH' THEN 0 WHEN 'LOW' THEN 2 ELSE 1 END,
                     id ASC
            LIMIT #{limit}
            """)
    List<Task> selectTodayTasks(@Param("userId") Long userId,
                                @Param("today") LocalDate today,
                                @Param("limit") int limit);

    /**
     * 看板「逾期任务」：未完成/未取消且截止日早于今天，按截止日升序，最多 limit 条。
     */
    @Select("""
            SELECT *
            FROM task
            WHERE user_id = #{userId}
              AND COALESCE(status, '') NOT IN ('DONE', 'CANCELLED')
              AND due_date IS NOT NULL
              AND due_date < #{today}
            ORDER BY due_date ASC, id ASC
            LIMIT #{limit}
            """)
    List<Task> selectOverdueTasks(@Param("userId") Long userId,
                                  @Param("today") LocalDate today,
                                  @Param("limit") int limit);

    /**
     * 看板「进行中」：status=DOING，最多 limit 条。
     */
    @Select("""
            SELECT *
            FROM task
            WHERE user_id = #{userId}
              AND status = 'DOING'
            ORDER BY id ASC
            LIMIT #{limit}
            """)
    List<Task> selectInProgressTasks(@Param("userId") Long userId, @Param("limit") int limit);
}
