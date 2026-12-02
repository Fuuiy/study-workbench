package com.example.demo.controller;

import com.example.demo.common.Result;
import com.example.demo.dto.MetricsDto;
import com.example.demo.service.MetricsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MetricsController {

    private final MetricsService metricsService;

    public MetricsController(MetricsService metricsService) {
        this.metricsService = metricsService;
    }

    @GetMapping("/metrics")
    public Result<MetricsDto> metrics() {
        return Result.ok(metricsService.compute());
    }
}
