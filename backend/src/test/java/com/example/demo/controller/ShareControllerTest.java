package com.example.demo.controller;

import com.example.demo.dto.PublicShareDto;
import com.example.demo.dto.ShareLinkDto;
import com.example.demo.service.ShareService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 分享接口：创建、列表、关闭，以及无需登录的公开只读接口。
 */
@WebMvcTest({ShareController.class, PublicShareController.class})
class ShareControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ShareService shareService;

    @Test
    @DisplayName("POST /shares 创建分享并返回随机 token")
    void createShare() throws Exception {
        when(shareService.create(any(), any())).thenReturn(share());

        mockMvc.perform(post("/shares")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"SKILL\",\"planId\":10}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.token").value("token-1"))
                .andExpect(jsonPath("$.data.type").value("SKILL"))
                .andExpect(jsonPath("$.data.active").value(true));
    }

    @Test
    @DisplayName("GET /shares 返回自己的分享列表")
    void listShares() throws Exception {
        when(shareService.list(any())).thenReturn(List.of(share()));

        mockMvc.perform(get("/shares"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].title").value("TypeScript 类型体操"))
                .andExpect(jsonPath("$.data[0].token").value("token-1"));
    }

    @Test
    @DisplayName("PUT /shares/{id}/close 关闭分享")
    void closeShare() throws Exception {
        ShareLinkDto closed = new ShareLinkDto(7L, "token-1", "SKILL", "TypeScript 类型体操", "编程",
                90, "2026-11-20", 10, null, 2, false, LocalDateTime.now());
        when(shareService.close(any(), eq(7L))).thenReturn(closed);

        mockMvc.perform(put("/shares/7/close"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(false));
    }

    @Test
    @DisplayName("GET /public/shares/{token} 无需登录即可看到单条内容")
    void publicShare() throws Exception {
        when(shareService.publicView("token-1")).thenReturn(new PublicShareDto(
                "RECORD", "精读第二章", "阅读", 30, "2026-12-01", null, null, 3, LocalDateTime.now()));

        mockMvc.perform(get("/public/shares/token-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.title").value("精读第二章"))
                .andExpect(jsonPath("$.data.durationMinutes").value(30))
                .andExpect(jsonPath("$.data.streakDays").value(3));
    }

    private ShareLinkDto share() {
        return new ShareLinkDto(7L, "token-1", "SKILL", "TypeScript 类型体操", "编程",
                90, "2026-11-20", 10, null, 2, true, LocalDateTime.now());
    }
}
