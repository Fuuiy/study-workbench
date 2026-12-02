package com.example.demo.controller;

import com.example.demo.common.ClientIpResolver;
import com.example.demo.common.Result;
import com.example.demo.common.UserContext;
import com.example.demo.dto.AuthResponse;
import com.example.demo.dto.ChangePasswordRequest;
import com.example.demo.dto.Credentials;
import com.example.demo.dto.UserDto;
import com.example.demo.service.AuthAttemptService;
import com.example.demo.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;
    private final AuthAttemptService attemptService;
    private final ClientIpResolver clientIpResolver;

    public AuthController(AuthService authService, AuthAttemptService attemptService,
                          ClientIpResolver clientIpResolver) {
        this.authService = authService;
        this.attemptService = attemptService;
        this.clientIpResolver = clientIpResolver;
    }

    /**
     * 注册后账号处于待审核状态，不签发 Token，需要管理员通过后才能登录。
     */
    @PostMapping("/register")
    public Result<UserDto> register(@RequestBody Credentials body, HttpServletRequest request) {
        attemptService.checkRegisterAllowed(clientIp(request));
        return Result.ok(authService.register(body.username(), body.password(),
                body.displayName(), body.applyNote()));
    }

    @PostMapping("/login")
    public Result<AuthResponse> login(@RequestBody Credentials body, HttpServletRequest request) {
        attemptService.checkLoginAllowed(clientIp(request), body.username());
        try {
            AuthResponse response = authService.login(body.username(), body.password());
            attemptService.clearLoginFailures(body.username());
            return Result.ok(response);
        } catch (IllegalArgumentException e) {
            attemptService.recordLoginFailure(body.username());
            throw e;
        }
    }

    /**
     * 前端刷新页面时用本地 Token 换取当前账号，校验登录态是否仍有效。
     */
    @GetMapping("/me")
    public Result<UserDto> me() {
        return Result.ok(authService.me(UserContext.getUserId()));
    }

    /**
     * 退出登录：作废该账号全部 Token，其他设备也需要重新登录。
     */
    @PostMapping("/logout")
    public Result<Void> logout() {
        authService.logoutAll(UserContext.getUserId());
        return Result.ok(null);
    }

    /**
     * 修改自己的密码：校验旧密码，成功后需要重新登录。
     */
    @PutMapping("/password")
    public Result<Void> changePassword(@RequestBody ChangePasswordRequest body) {
        authService.changePassword(UserContext.getUserId(), body.currentPassword(), body.newPassword());
        return Result.ok(null);
    }

    private String clientIp(HttpServletRequest request) {
        return clientIpResolver.resolve(request);
    }
}
