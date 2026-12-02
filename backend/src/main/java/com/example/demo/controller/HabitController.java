package com.example.demo.controller;

import com.example.demo.common.Result;
import com.example.demo.dto.HabitDto;
import com.example.demo.entity.Habit;
import com.example.demo.entity.HabitLog;
import com.example.demo.service.HabitService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/habits")
public class HabitController {

    private final HabitService habitService;

    public HabitController(HabitService habitService) {
        this.habitService = habitService;
    }

    @GetMapping
    public Result<List<HabitDto>> list() {
        return Result.ok(habitService.listActive());
    }

    @PostMapping
    public Result<Habit> create(@RequestBody Habit habit) {
        habit.setId(null);
        habitService.save(habit);
        return Result.ok(habit);
    }

    @PutMapping("/{id}")
    public Result<Habit> update(@PathVariable Long id, @RequestBody Habit habit) {
        habit.setId(id);
        habitService.save(habit);
        return Result.ok(habit);
    }

    @DeleteMapping("/{id}")
    public Result<Void> archive(@PathVariable Long id) {
        habitService.archive(id);
        return Result.ok(null);
    }

    /**
     * 打卡：status= DONE 或 SKIPPED；同一天重复提交会覆盖。
     */
    @PostMapping("/{id}/logs")
    public Result<HabitLog> log(@PathVariable Long id, @RequestBody HabitLog log) {
        return Result.ok(habitService.log(id, log));
    }

    @DeleteMapping("/{id}/logs")
    public Result<Void> removeLog(@PathVariable Long id, @RequestParam(required = false) String date) {
        habitService.removeLog(id, date);
        return Result.ok(null);
    }
}
