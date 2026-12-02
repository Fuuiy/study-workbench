package com.example.demo.controller;

import com.example.demo.dto.AdminAuditLogDto;
import com.example.demo.service.AdminService;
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

/**
 * 管理员审计日志接口。
 */
@WebMvcTest(AdminAuditController.class)
class AdminAuditControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AdminService adminService;

    @Test
    @DisplayName("GET /admin/audit-logs 返回最近操作记录")
    void listAuditLogs() throws Exception {
        when(adminService.listAuditLogs(50)).thenReturn(List.of(
                new AdminAuditLogDto(1L, "owner", "RESET_PASSWORD", "member", "重置了该账号的密码",
                        LocalDateTime.now())));

        mockMvc.perform(get("/admin/audit-logs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data[0].operatorUsername").value("owner"))
                .andExpect(jsonPath("$.data[0].targetUsername").value("member"));
    }
}
