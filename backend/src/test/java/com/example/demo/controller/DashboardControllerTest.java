package com.example.demo.controller;

import com.example.demo.dto.DashboardDto;
import com.example.demo.dto.MetricsDto;
import com.example.demo.service.DashboardService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 总览看板接口（/dashboard）MockMvc 测试。
 */
@WebMvcTest(DashboardController.class)
class DashboardControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private DashboardService dashboardService;

    @Test
    @DisplayName("GET /dashboard 返回看板各区块与指标")
    void getDashboard() throws Exception {
        MetricsDto metrics = new MetricsDto(0, 0, null, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, List.of());
        DashboardDto dashboard = new DashboardDto(
                List.of(), List.of(), List.of(), List.of(), null, List.of(), metrics);
        when(dashboardService.build()).thenReturn(dashboard);

        mockMvc.perform(get("/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.todayTasks").isEmpty())
                .andExpect(jsonPath("$.data.overdueTasks").isEmpty())
                .andExpect(jsonPath("$.data.weekPlans").isEmpty())
                .andExpect(jsonPath("$.data.inProgress").isEmpty())
                .andExpect(jsonPath("$.data.latestReview").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.data.habits").isEmpty())
                .andExpect(jsonPath("$.data.metrics").exists())
                .andExpect(jsonPath("$.data.metrics.todayStudyMinutes").value(0));
    }
}
