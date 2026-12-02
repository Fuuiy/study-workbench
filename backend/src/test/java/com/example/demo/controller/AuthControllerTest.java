package com.example.demo.controller;

import com.example.demo.common.ClientIpResolver;
import com.example.demo.dto.UserDto;
import com.example.demo.service.AuthAttemptService;
import com.example.demo.service.AuthService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 注册 / 登录接口：统一响应结构、业务错误提示与 HTTP 状态码。
 */
@WebMvcTest(AuthController.class)
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AuthService authService;

    @MockBean
    private AuthAttemptService attemptService;

    @MockBean
    private ClientIpResolver clientIpResolver;

    @Test
    @DisplayName("POST /auth/register 返回账号信息但不返回 Token（等待审核）")
    void registerReturnsPendingUserWithoutToken() throws Exception {
        when(authService.register("alice", "secret123", "Alice", "想记录每天的学习进度"))
                .thenReturn(new UserDto(1L, "alice", "Alice", false));

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alice\",\"password\":\"secret123\",\"displayName\":\"Alice\","
                                + "\"applyNote\":\"想记录每天的学习进度\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.username").value("alice"))
                .andExpect(jsonPath("$.data.isAdmin").value(false))
                .andExpect(jsonPath("$.data.token").doesNotExist());

        verify(authService).register("alice", "secret123", "Alice", "想记录每天的学习进度");
    }

    @Test
    @DisplayName("POST /auth/login 请求体为 JSON null 返回 400 而非 500")
    void loginWithNullBodyReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("null"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001))
                .andExpect(jsonPath("$.message").value("请求体不能为空"));
    }

    @Test
    @DisplayName("POST /auth/login 未归类的校验异常返回 HTTP 400 与通用参数错误码 10000")
    void loginFailureReturnsBusinessError() throws Exception {
        when(authService.login(any(), any()))
                .thenThrow(new IllegalArgumentException("用户名或密码不正确"));

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alice\",\"password\":\"bad-pass\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10000))
                .andExpect(jsonPath("$.message").value("用户名或密码不正确"));

        verify(attemptService).recordLoginFailure("alice");
    }
}
