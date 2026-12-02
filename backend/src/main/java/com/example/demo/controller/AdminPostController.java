package com.example.demo.controller;

import com.example.demo.common.Result;
import com.example.demo.common.UserContext;
import com.example.demo.dto.PageResult;
import com.example.demo.dto.PostDto;
import com.example.demo.service.PostService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理员广场内容管理：/admin/** 由 AuthFilter 统一校验管理员身份。
 */
@RestController
@RequestMapping("/admin/posts")
public class AdminPostController {

    private final PostService postService;

    public AdminPostController(PostService postService) {
        this.postService = postService;
    }

    @GetMapping
    public Result<PageResult<PostDto>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(postService.adminList(UserContext.getUserId(), page, size));
    }

    @PutMapping("/{id}/take-down")
    public Result<Void> takeDown(@PathVariable Long id) {
        postService.takeDown(UserContext.getUserId(), id);
        return Result.ok(null);
    }
}
