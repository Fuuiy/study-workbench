package com.example.demo.dto;

/**
 * 帖子详情：帖子本身 + 第一页评论（后续评论通过 /posts/{id}/comments 分页加载）。
 */
public record PostDetailDto(PostDto post, PageResult<PostCommentDto> comments) {
}
