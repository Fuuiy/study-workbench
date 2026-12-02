package com.example.demo.controller;

import com.example.demo.common.Result;
import com.example.demo.dto.AdminAuditLogDto;
import com.example.demo.service.AdminService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理员操作审计日志，仅管理员可访问（由 AuthFilter 统一拦截 /admin/**）。
 */
@RestController
@RequestMapping("/admin/audit-logs")
public class AdminAuditController {

    private final AdminService adminService;

    public AdminAuditController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping
    public Result<List<AdminAuditLogDto>> list(@RequestParam(defaultValue = "50") int limit) {
        return Result.ok(adminService.listAuditLogs(limit));
    }
}
