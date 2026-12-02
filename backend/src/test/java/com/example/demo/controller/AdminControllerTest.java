package com.example.demo.controller;

import com.example.demo.dto.AdminUserDto;
import com.example.demo.dto.PageResult;
import com.example.demo.service.AdminService;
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
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 后台管理接口：列表、重置密码、启用/停用（权限由 AuthFilter 在完整上下文中校验）。
 */
@WebMvcTest(AdminController.class)
class AdminControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AdminService adminService;

    @Test
    @DisplayName("GET /admin/users 返回用户与状态")
    void listUsers() throws Exception {
        when(adminService.listUsers(1, 10)).thenReturn(PageResult.of(List.of(
                new AdminUserDto(1L, "owner", "主账号", true, false, LocalDateTime.now(),
                        null, "APPROVED", null, null),
                new AdminUserDto(2L, "member", "成员", false, true, LocalDateTime.now(),
                        null, "APPROVED", null, null)), 1, 10, 2));

        mockMvc.perform(get("/admin/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.items[1].disabled").value(true))
                .andExpect(jsonPath("$.data.items[0].isAdmin").value(true))
                .andExpect(jsonPath("$.data.items[0].reviewStatus").value("APPROVED"));
    }

    @Test
    @DisplayName("GET /admin/users/pending 返回待审核注册申请")
    void listPendingUsers() throws Exception {
        when(adminService.listPendingUsers(1, 10)).thenReturn(PageResult.of(List.of(
                new AdminUserDto(3L, "newbie", "新人", false, false, LocalDateTime.now(),
                        "想用工作台规划考研复习", "PENDING", null, null)), 1, 10, 1));

        mockMvc.perform(get("/admin/users/pending"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].username").value("newbie"))
                .andExpect(jsonPath("$.data.items[0].applyNote").value("想用工作台规划考研复习"))
                .andExpect(jsonPath("$.data.items[0].reviewStatus").value("PENDING"));
    }

    @Test
    @DisplayName("PUT /admin/users/{id}/review 不填理由也能直接拒绝")
    void rejectUserWithoutReason() throws Exception {
        mockMvc.perform(put("/admin/users/3/review")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approved\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(adminService).reviewUser(any(), eq(3L), eq(false), isNull());
    }

    @Test
    @DisplayName("PUT /admin/users/{id}/review 拒绝时携带原因")
    void rejectUser() throws Exception {
        mockMvc.perform(put("/admin/users/3/review")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approved\":false,\"reason\":\"资料不完整\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(adminService).reviewUser(any(), eq(3L), eq(false), eq("资料不完整"));
    }

    @Test
    @DisplayName("PUT /admin/users/{id}/review 请求体为 JSON null 返回 400 而非 500")
    void reviewWithNullBodyReturnsBadRequest() throws Exception {
        mockMvc.perform(put("/admin/users/3/review")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("null"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001))
                .andExpect(jsonPath("$.message").value("请求体不能为空"));
    }

    @Test
    @DisplayName("PUT /admin/users/{id}/status 切换停用状态")
    void updateStatus() throws Exception {
        mockMvc.perform(put("/admin/users/2/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"disabled\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(adminService).setDisabled(any(), eq(2L), eq(true));
    }

    @Test
    @DisplayName("PUT /admin/users/{id}/password 重置密码")
    void resetPassword() throws Exception {
        mockMvc.perform(put("/admin/users/2/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"newpass123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(adminService).resetPassword(any(), eq(2L), eq("newpass123"));
    }
}
