package com.example.demo.auth;

import com.example.demo.common.ErrorCode;
import com.example.demo.common.Result;
import com.example.demo.common.UserContext;
import com.example.demo.entity.AppUser;
import com.example.demo.mapper.AppUserMapper;
import com.example.demo.service.AuthService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;

/**
 * 登录与管理员鉴权：在进入 Spring MVC 之前统一拦截，因此方法不匹配、没有对应 handler 的
 * /admin 请求也会先走 401 / 403，而不是直接落到 404 / 405，避免绕过。
 * 注册、登录、公开分享页与 /error 不需要登录。
 */
public class AuthFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(AuthFilter.class);
    private static final String INTERNAL_ERROR_MESSAGE = "服务器开小差了，请稍后重试";
    private static final Set<String> PUBLIC_PATHS = Set.of("/auth/register", "/auth/login", "/error");
    private static final String ADMIN_PREFIX = "/admin";

    private final AuthService authService;
    private final AppUserMapper userMapper;
    private final ObjectMapper objectMapper;

    public AuthFilter(AuthService authService, AppUserMapper userMapper, ObjectMapper objectMapper) {
        this.authService = authService;
        this.userMapper = userMapper;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            chain.doFilter(request, response);
            return;
        }
        String path = pathOf(request);
        if (isPublic(path)) {
            chain.doFilter(request, response);
            return;
        }

        Long userId;
        try {
            userId = authService.resolveToken(extractToken(request.getHeader("Authorization")));
        } catch (RuntimeException e) {
            writeInternalError(response, e);
            return;
        }
        if (userId == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                    Result.error(ErrorCode.NOT_LOGGED_IN, "未登录或登录已过期"));
            return;
        }
        try {
            if (isAdminPath(path)) {
                boolean admin;
                try {
                    admin = isAdmin(userId);
                } catch (RuntimeException e) {
                    writeInternalError(response, e);
                    return;
                }
                if (!admin) {
                    writeError(response, HttpServletResponse.SC_FORBIDDEN,
                            Result.error(ErrorCode.FORBIDDEN, "需要管理员权限"));
                    return;
                }
            }
            UserContext.setUserId(userId);
            chain.doFilter(request, response);
        } finally {
            UserContext.clear();
        }
    }

    private void writeInternalError(HttpServletResponse response, RuntimeException e) throws IOException {
        // Filter 在进入 Spring MVC 之前执行，@RestControllerAdvice 捕获不到，这里保持统一的 Result 结构
        log.error("鉴权过程数据库异常", e);
        writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                Result.error(ErrorCode.INTERNAL_ERROR, INTERNAL_ERROR_MESSAGE));
    }

    private boolean isPublic(String path) {
        return PUBLIC_PATHS.contains(path) || path.startsWith("/public/") || path.equals("/public");
    }

    private boolean isAdminPath(String path) {
        return path.equals(ADMIN_PREFIX) || path.startsWith(ADMIN_PREFIX + "/");
    }

    private boolean isAdmin(Long userId) {
        AppUser user = userMapper.selectById(userId);
        return user != null && Boolean.TRUE.equals(user.getIsAdmin());
    }

    private String pathOf(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath)) {
            return uri.substring(contextPath.length());
        }
        return uri;
    }

    private void writeError(HttpServletResponse response, int status, Result<Void> body) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("application/json;charset=UTF-8");
        objectMapper.writeValue(response.getWriter(), body);
    }

    public static String extractToken(String authorization) {
        if (authorization == null) {
            return null;
        }
        String value = authorization.trim();
        if (value.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return value.substring(7).trim();
        }
        return null;
    }
}
