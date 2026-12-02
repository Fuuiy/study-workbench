package com.example.demo.controller;

import com.example.demo.common.Result;
import com.example.demo.dto.ReviewSummaryDto;
import com.example.demo.entity.Review;
import com.example.demo.service.ReviewService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/reviews")
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @GetMapping
    public Result<List<Review>> list(@RequestParam(required = false) String type) {
        return Result.ok(reviewService.list(type));
    }

    @GetMapping("/summary")
    public Result<ReviewSummaryDto> summary(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return Result.ok(reviewService.summary(type, date));
    }

    @PostMapping
    public Result<Review> save(@RequestBody Review review) {
        return Result.ok(reviewService.save(review));
    }

    @PutMapping("/{id}")
    public Result<Review> update(@PathVariable Long id, @RequestBody Review review) {
        return Result.ok(reviewService.update(id, review));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        reviewService.delete(id);
        return Result.ok(null);
    }
}
