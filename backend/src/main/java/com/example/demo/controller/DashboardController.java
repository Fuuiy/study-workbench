package com.example.demo.controller;

import com.example.demo.common.Result;
import com.example.demo.dto.DashboardDto;
import com.example.demo.service.DashboardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/dashboard")
    public Result<DashboardDto> dashboard() {
        return Result.ok(dashboardService.build());
    }
}
