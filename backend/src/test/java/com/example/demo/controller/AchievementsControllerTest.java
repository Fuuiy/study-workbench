package com.example.demo.controller;

import com.example.demo.dto.AchievementsDto;
import com.example.demo.service.AchievementsService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AchievementsController.class)
class AchievementsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AchievementsService achievementsService;

    @Test
    @DisplayName("GET /achievements 返回技能、趋势、习惯与月份归档")
    void getAchievements() throws Exception {
        AchievementsDto dto = new AchievementsDto(
                4, 130, 2, 3, 90,
                List.of(new AchievementsDto.SkillSummary(10L, "TypeScript 类型体操", "编程", 40,
                        "2026-11-20", "2026-12-20", 90, 10)),
                List.of(new AchievementsDto.TrendPoint("2026-12", "12 月", 90, 3)),
                new AchievementsDto.MonthHabit("2026 年 12 月", 5, 8, 62.5, List.of(
                        new AchievementsDto.HabitStat(1L, "晨读", "#2f6f5e", "书", 5, 8, 62.5))),
                List.of(new AchievementsDto.MonthArchive("2026-12", "2026 年 12 月", 3, 90, List.of(
                        new AchievementsDto.SubjectGroup("阅读", 1, 60, List.of(
                                new AchievementsDto.Item(1L, "精读第二章", "STUDY", "阅读", 60,
                                        LocalDateTime.of(2026, 12, 1, 9, 0)))))))
        );
        when(achievementsService.build()).thenReturn(dto);

        mockMvc.perform(get("/achievements"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.totalCompletedTasks").value(4))
                .andExpect(jsonPath("$.data.skills[0].title").value("TypeScript 类型体操"))
                .andExpect(jsonPath("$.data.skills[0].studyMinutes").value(90))
                .andExpect(jsonPath("$.data.skills[0].dayNumber").value(10))
                .andExpect(jsonPath("$.data.trend[0].minutes").value(90))
                .andExpect(jsonPath("$.data.habit.adherenceRate").value(62.5))
                .andExpect(jsonPath("$.data.months[0].label").value("2026 年 12 月"))
                .andExpect(jsonPath("$.data.months[0].subjects[0].items[0].name").value("精读第二章"));
    }
}
