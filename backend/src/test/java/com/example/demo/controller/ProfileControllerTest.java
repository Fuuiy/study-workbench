package com.example.demo.controller;

import com.example.demo.dto.ProfileDto;
import com.example.demo.service.ProfileService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProfileController.class)
class ProfileControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ProfileService profileService;

    @Test
    @DisplayName("GET /profile 返回账号信息与累计学习数据")
    void getProfile() throws Exception {
        ProfileDto profile = new ProfileDto(
                1L, "owner", "小 A", true, LocalDateTime.of(2026, 1, 2, 3, 4), 90, 3, 2);
        when(profileService.build(any())).thenReturn(profile);

        mockMvc.perform(get("/profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.username").value("owner"))
                .andExpect(jsonPath("$.data.displayName").value("小 A"))
                .andExpect(jsonPath("$.data.totalStudyMinutes").value(90))
                .andExpect(jsonPath("$.data.completedTasks").value(3))
                .andExpect(jsonPath("$.data.streakDays").value(2));
    }
}
