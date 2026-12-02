package com.example.demo.controller;

import com.example.demo.common.Result;
import com.example.demo.common.UserContext;
import com.example.demo.dto.ShareCreateRequest;
import com.example.demo.dto.ShareLinkDto;
import com.example.demo.service.ShareService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/shares")
public class ShareController {

    private final ShareService shareService;

    public ShareController(ShareService shareService) {
        this.shareService = shareService;
    }

    @GetMapping
    public Result<List<ShareLinkDto>> list() {
        return Result.ok(shareService.list(UserContext.getUserId()));
    }

    @PostMapping
    public Result<ShareLinkDto> create(@RequestBody ShareCreateRequest body) {
        return Result.ok(shareService.create(UserContext.getUserId(), body));
    }

    @PutMapping("/{id}/close")
    public Result<ShareLinkDto> close(@PathVariable Long id) {
        return Result.ok(shareService.close(UserContext.getUserId(), id));
    }
}
