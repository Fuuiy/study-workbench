package com.example.demo.controller;

import com.example.demo.common.Result;
import com.example.demo.dto.AchievementsDto;
import com.example.demo.service.AchievementsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/achievements")
public class AchievementsController {

    private final AchievementsService achievementsService;

    public AchievementsController(AchievementsService achievementsService) {
        this.achievementsService = achievementsService;
    }

    @GetMapping
    public Result<AchievementsDto> achievements() {
        return Result.ok(achievementsService.build());
    }
}
