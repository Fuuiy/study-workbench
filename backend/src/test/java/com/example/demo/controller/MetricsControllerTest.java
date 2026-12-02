package com.example.demo.controller;

import com.example.demo.dto.MetricsDto;
import com.example.demo.service.MetricsService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 指标接口（/metrics）MockMvc 测试：字段与嵌套的每日时长结构。
 */
@WebMvcTest(MetricsController.class)
class MetricsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private MetricsService metricsService;

    @Test
    @DisplayName("GET /metrics 返回完整指标结构与近 7 天曲线")
    void getMetrics() throws Exception {
        String today = LocalDate.now().toString();
        MetricsDto metrics = new MetricsDto(
                25, 120, 12.5,
                80.0, 5, 4,
                60.0, 5, 3,
                110.0, 1.2,
                75.0, 3, 4,
                1, 6, 2,
                List.of(new MetricsDto.DailyMinutes(today, "12/1", 25)));
        when(metricsService.compute()).thenReturn(metrics);

        mockMvc.perform(get("/metrics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.todayStudyMinutes").value(25))
                .andExpect(jsonPath("$.data.weekStudyMinutes").value(120))
                .andExpect(jsonPath("$.data.weekChangePercent").value(12.5))
                .andExpect(jsonPath("$.data.commitmentCompletionRate").value(80.0))
                .andExpect(jsonPath("$.data.dueCount").value(5))
                .andExpect(jsonPath("$.data.dueDoneCount").value(4))
                .andExpect(jsonPath("$.data.planExecutionRate").value(60.0))
                .andExpect(jsonPath("$.data.durationCompletionRate").value(110.0))
                .andExpect(jsonPath("$.data.estimationDeviation").value(1.2))
                .andExpect(jsonPath("$.data.habitAdherenceRate").value(75.0))
                .andExpect(jsonPath("$.data.overdueTasks").value(1))
                .andExpect(jsonPath("$.data.activeTasks").value(6))
                .andExpect(jsonPath("$.data.postponedTotal").value(2))
                .andExpect(jsonPath("$.data.weekly[0].date").value(today))
                .andExpect(jsonPath("$.data.weekly[0].label").value("12/1"))
                .andExpect(jsonPath("$.data.weekly[0].minutes").value(25));
    }

    @Test
    @DisplayName("GET /metrics 无上周数据时 weekChangePercent 为 null")
    void getMetricsWithNullWeekChange() throws Exception {
        MetricsDto metrics = new MetricsDto(0, 0, null, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, List.of());
        when(metricsService.compute()).thenReturn(metrics);

        mockMvc.perform(get("/metrics"))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.weekChangePercent").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.data.weekly").isEmpty());
    }
}
