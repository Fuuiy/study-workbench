package com.example.demo.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 广场帖子展示数据。liked / favorited / status 均按当前登录用户与访问场景填充。
 */
public record PostDto(
        Long id,
        Long authorId,
        String authorName,
        String content,
        Long planId,
        String planTitle,
        String studyStatus,
        List<ImageDto> images,
        int likeCount,
        int favoriteCount,
        int commentCount,
        boolean liked,
        boolean favorited,
        String status,
        LocalDateTime createdAt
) {

    public record ImageDto(Long id, String url, String contentType) {
    }
}
