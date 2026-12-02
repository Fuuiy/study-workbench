package com.example.demo.dto;

public record PostInteractionDto(
        boolean liked,
        boolean favorited,
        int likeCount,
        int favoriteCount
) {
}
