package com.example.demo.controller;

import com.example.demo.common.Result;
import com.example.demo.common.UserContext;
import com.example.demo.dto.PageResult;
import com.example.demo.dto.PostCommentDto;
import com.example.demo.dto.PostCommentRequest;
import com.example.demo.dto.PostDetailDto;
import com.example.demo.dto.PostDto;
import com.example.demo.dto.PostInteractionDto;
import com.example.demo.service.PostService;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;
import java.util.List;

/**
 * 学习广场接口：全部需要登录（由 AuthFilter 统一拦截）。
 */
@RestController
@RequestMapping("/posts")
public class PostController {

    private final PostService postService;

    public PostController(PostService postService) {
        this.postService = postService;
    }

    @GetMapping
    public Result<PageResult<PostDto>> feed(@RequestParam(defaultValue = "latest") String sort,
                                            @RequestParam(defaultValue = "1") int page,
                                            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(postService.feed(UserContext.getUserId(), sort, page, size));
    }

    @GetMapping("/favorites")
    public Result<List<PostDto>> favorites() {
        return Result.ok(postService.favorites(UserContext.getUserId()));
    }

    @GetMapping("/{id}")
    public Result<PostDetailDto> detail(@PathVariable Long id,
                                        @RequestParam(defaultValue = "1") int commentPage,
                                        @RequestParam(defaultValue = "20") int commentSize) {
        return Result.ok(postService.detail(UserContext.getUserId(), id, commentPage, commentSize));
    }

    @GetMapping("/{id}/comments")
    public Result<PageResult<PostCommentDto>> comments(@PathVariable Long id,
                                                       @RequestParam(defaultValue = "1") int page,
                                                       @RequestParam(defaultValue = "20") int size) {
        return Result.ok(postService.commentsPage(id, page, size));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<PostDto> create(@RequestParam(required = false) String content,
                                  @RequestParam(required = false) Long planId,
                                  @RequestParam(required = false) String studyStatus,
                                  @RequestParam(required = false) List<MultipartFile> images) {
        return Result.ok(postService.create(UserContext.getUserId(), content, planId, studyStatus, images));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        postService.deletePost(UserContext.getUserId(), id);
        return Result.ok(null);
    }

    @PostMapping("/{id}/like")
    public Result<PostInteractionDto> like(@PathVariable Long id) {
        return Result.ok(postService.toggleLike(UserContext.getUserId(), id));
    }

    @PostMapping("/{id}/favorite")
    public Result<PostInteractionDto> favorite(@PathVariable Long id) {
        return Result.ok(postService.toggleFavorite(UserContext.getUserId(), id));
    }

    @PostMapping("/{id}/comments")
    public Result<PostCommentDto> comment(@PathVariable Long id, @RequestBody PostCommentRequest body) {
        return Result.ok(postService.comment(UserContext.getUserId(), id, body == null ? null : body.content()));
    }

    @DeleteMapping("/{postId}/comments/{commentId}")
    public Result<Void> deleteComment(@PathVariable Long postId, @PathVariable Long commentId) {
        postService.deleteComment(UserContext.getUserId(), postId, commentId);
        return Result.ok(null);
    }

    @GetMapping("/images/{fileName}")
    public ResponseEntity<Resource> image(@PathVariable String fileName) {
        Resource resource = postService.loadImage(fileName);
        MediaType mediaType;
        try {
            mediaType = MediaType.parseMediaType(postService.imageContentType(fileName));
        } catch (RuntimeException e) {
            mediaType = MediaType.APPLICATION_OCTET_STREAM;
        }
        return ResponseEntity.ok()
                .contentType(mediaType)
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate())
                .body(resource);
    }
}
