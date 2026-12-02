package com.example.demo.auth;

import com.example.demo.common.UserContext;
import com.example.demo.entity.AppUser;
import com.example.demo.mapper.AppUserMapper;
import com.example.demo.service.AuthService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 鉴权 Filter：未登录 401、非管理员访问 /admin 403（含方法不匹配的请求）、管理员放行、公开接口跳过。
 */
@ExtendWith(MockitoExtension.class)
class AuthFilterTest {

    @Mock
    private AuthService authService;

    @Mock
    private AppUserMapper userMapper;

    private AuthFilter filter;

    @BeforeEach
    void setUp() {
        filter = new AuthFilter(authService, userMapper, new ObjectMapper());
    }

    @Test
    @DisplayName("没有 Token 访问受保护接口返回 401")
    void missingTokenReturnsUnauthorized() throws Exception {
        when(authService.resolveToken(any())).thenReturn(null);

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setMethod("GET");
        request.setRequestURI("/plans");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsString()).contains("\"code\":11000").contains("未登录");
        assertThat(chain.getRequest()).isNull();
    }

    @Test
    @DisplayName("普通用户访问 /admin 返回 403")
    void nonAdminIsForbidden() throws Exception {
        when(authService.resolveToken("t")).thenReturn(2L);
        when(userMapper.selectById(2L)).thenReturn(user(2L, false));

        MockHttpServletResponse response = invoke("GET", "/admin/users", true);
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString()).contains("\"code\":11001");
    }

    @Test
    @DisplayName("方法不匹配的 /admin 请求同样先鉴权，普通用户仍是 403")
    void nonAdminMethodMismatchStillChecked() throws Exception {
        when(authService.resolveToken("t")).thenReturn(2L);
        when(userMapper.selectById(2L)).thenReturn(user(2L, false));

        MockHttpServletResponse response = invoke("DELETE", "/admin/users/1", true);
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString()).contains("\"code\":11001");
    }

    @Test
    @DisplayName("带 context-path 的 /api/admin 请求同样识别为管理员路径")
    void contextPathIsStripped() throws Exception {
        when(authService.resolveToken("t")).thenReturn(2L);
        when(userMapper.selectById(2L)).thenReturn(user(2L, false));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setMethod("GET");
        request.setRequestURI("/api/admin/users");
        request.setContextPath("/api");
        request.addHeader("Authorization", "Bearer t");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());
        assertThat(response.getStatus()).isEqualTo(403);
    }

    @Test
    @DisplayName("管理员访问 /admin 放行并写入当前用户")
    void adminIsAllowed() throws Exception {
        when(authService.resolveToken("t")).thenReturn(1L);
        when(userMapper.selectById(1L)).thenReturn(user(1L, true));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setMethod("GET");
        request.setRequestURI("/admin/users");
        request.addHeader("Authorization", "Bearer t");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<Long> seenUserId = new AtomicReference<>();

        filter.doFilter(request, response, (req, res) -> seenUserId.set(UserContext.getUserId()));

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(seenUserId).hasValue(1L);
        assertThat(UserContext.getUserId()).isNull();
    }

    @Test
    @DisplayName("鉴权查询数据库异常时返回统一 Result 结构的 500")
    void databaseErrorReturnsUnifiedResult() throws Exception {
        when(authService.resolveToken("t")).thenThrow(new RuntimeException("db down"));

        MockHttpServletResponse response = invoke("GET", "/plans", true);

        assertThat(response.getStatus()).isEqualTo(500);
        assertThat(response.getContentType()).contains("application/json");
        assertThat(response.getContentAsString()).contains("\"code\":50000").contains("服务器开小差了");
    }

    @Test
    @DisplayName("公开分享页与登录接口不需要 Token")
    void publicPathsSkipAuth() throws Exception {
        MockHttpServletResponse shareResponse = invoke("GET", "/public/shares/abc", false);
        MockHttpServletResponse loginResponse = invoke("POST", "/auth/login", false);

        assertThat(shareResponse.getStatus()).isEqualTo(200);
        assertThat(loginResponse.getStatus()).isEqualTo(200);
        verify(authService, never()).resolveToken(any());
    }

    private MockHttpServletResponse invoke(String method, String uri, boolean withToken) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setMethod(method);
        request.setRequestURI(uri);
        if (withToken) {
            request.addHeader("Authorization", "Bearer t");
        }
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }

    private AppUser user(Long id, boolean admin) {
        AppUser user = new AppUser();
        user.setId(id);
        user.setIsAdmin(admin);
        user.setDisabled(false);
        return user;
    }
}
