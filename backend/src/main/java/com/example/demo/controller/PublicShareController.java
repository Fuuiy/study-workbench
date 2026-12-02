package com.example.demo.controller;

import com.example.demo.common.Result;
import com.example.demo.dto.PublicShareDto;
import com.example.demo.service.ShareService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * 公开只读分享页接口：无需登录，只返回 token 对应的一条分享快照。
 */
@RestController
public class PublicShareController {

    private final ShareService shareService;

    public PublicShareController(ShareService shareService) {
        this.shareService = shareService;
    }

    @GetMapping("/public/shares/{token}")
    public Result<PublicShareDto> view(@PathVariable String token) {
        return Result.ok(shareService.publicView(token));
    }
}
