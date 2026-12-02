package com.example.demo.controller;

import com.example.demo.common.Result;
import com.example.demo.common.UserContext;
import com.example.demo.dto.AdminUserDto;
import com.example.demo.dto.PageResult;
import com.example.demo.dto.PasswordRequest;
import com.example.demo.dto.ReviewRequest;
import com.example.demo.dto.StatusRequest;
import com.example.demo.service.AdminService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 后台账号管理，仅管理员可访问（由 AuthFilter 统一拦截 /admin/**）。
 */
@RestController
@RequestMapping("/admin/users")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping
    public Result<PageResult<AdminUserDto>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(adminService.listUsers(page, size));
    }

    /**
     * 待审核注册申请列表（分页）。
     */
    @GetMapping("/pending")
    public Result<PageResult<AdminUserDto>> pending(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(adminService.listPendingUsers(page, size));
    }

    /**
     * 审核注册申请：通过后账号才能登录；拒绝理由选填。
     */
    @PutMapping("/{id}/review")
    public Result<Void> review(@PathVariable Long id, @RequestBody ReviewRequest body) {
        adminService.reviewUser(UserContext.getUserId(), id, Boolean.TRUE.equals(body.approved()), body.reason());
        return Result.ok(null);
    }

    @PutMapping("/{id}/password")
    public Result<Void> resetPassword(@PathVariable Long id, @RequestBody PasswordRequest body) {
        adminService.resetPassword(UserContext.getUserId(), id, body.password());
        return Result.ok(null);
    }

    /**
     * 启用 / 停用账号。停用不会删除任何业务数据，只禁止登录并作废 Token。
     */
    @PutMapping("/{id}/status")
    public Result<Void> updateStatus(@PathVariable Long id, @RequestBody StatusRequest body) {
        adminService.setDisabled(UserContext.getUserId(), id, Boolean.TRUE.equals(body.disabled()));
        return Result.ok(null);
    }
}
