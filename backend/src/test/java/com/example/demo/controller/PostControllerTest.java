package com.example.demo.controller;

import com.example.demo.dto.PageResult;
import com.example.demo.dto.PostCommentDto;
import com.example.demo.dto.PostDetailDto;
import com.example.demo.dto.PostDto;
import com.example.demo.dto.PostInteractionDto;
import com.example.demo.service.PostService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PostController.class)
class PostControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PostService postService;

    @Test
    @DisplayName("GET /posts 返回分页 Feed")
    void feed() throws Exception {
        when(postService.feed(any(), eq("latest"), eq(1), eq(10)))
                .thenReturn(PageResult.of(List.of(samplePost()), 1, 10, 1));

        mockMvc.perform(get("/posts").param("sort", "latest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.size").value(10))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.hasMore").value(false))
                .andExpect(jsonPath("$.data.items[0].content").value("今天练习了泛型"))
                .andExpect(jsonPath("$.data.items[0].images[0].url").value("/api/posts/images/a.png"));
    }

    @Test
    @DisplayName("GET /posts/{id} 返回帖子与分页评论")
    void detail() throws Exception {
        PostCommentDto comment = new PostCommentDto(9L, 5L, 1L, "学习者1", "很有启发", LocalDateTime.now());
        when(postService.detail(any(), eq(5L), eq(2), eq(20)))
                .thenReturn(new PostDetailDto(samplePost(), PageResult.of(List.of(comment), 2, 20, 21)));

        mockMvc.perform(get("/posts/5").param("commentPage", "2").param("commentSize", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.post.id").value(5))
                .andExpect(jsonPath("$.data.comments.page").value(2))
                .andExpect(jsonPath("$.data.comments.total").value(21))
                .andExpect(jsonPath("$.data.comments.hasMore").value(false))
                .andExpect(jsonPath("$.data.comments.items[0].content").value("很有启发"));
    }

    @Test
    @DisplayName("GET /posts/{id}/comments 单独分页拉取评论")
    void commentsPage() throws Exception {
        PostCommentDto comment = new PostCommentDto(9L, 5L, 1L, "学习者1", "很有启发", LocalDateTime.now());
        when(postService.commentsPage(eq(5L), eq(1), eq(20)))
                .thenReturn(PageResult.of(List.of(comment), 1, 20, 1));

        mockMvc.perform(get("/posts/5/comments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].content").value("很有启发"))
                .andExpect(jsonPath("$.data.total").value(1));
    }

    @Test
    @DisplayName("评论请求体为 JSON null 返回 400 而非 500")
    void commentWithNullBody() throws Exception {
        mockMvc.perform(post("/posts/5/comments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("null"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }

    @Test
    @DisplayName("发帖使用非 multipart 媒体类型返回 415")
    void createWithWrongMediaType() throws Exception {
        mockMvc.perform(post("/posts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"hi\"}"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value(30002));
    }

    @Test
    @DisplayName("POST /posts 解析 multipart 文字、计划和图片")
    void createPost() throws Exception {
        when(postService.create(any(), any(), any(), any(), any())).thenReturn(samplePost());
        MockMultipartFile image = new MockMultipartFile("images", "a.png", "image/png", new byte[]{1, 2});

        mockMvc.perform(multipart("/posts")
                        .file(image)
                        .param("content", "今天练习了泛型")
                        .param("planId", "10")
                        .param("studyStatus", "ONGOING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.planTitle").value("TypeScript 类型体操"))
                .andExpect(jsonPath("$.data.studyStatus").value("ONGOING"));
    }

    @Test
    @DisplayName("POST /posts/{id}/like 返回最新互动状态")
    void like() throws Exception {
        when(postService.toggleLike(any(), eq(5L))).thenReturn(new PostInteractionDto(true, false, 1, 0));

        mockMvc.perform(post("/posts/5/like"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.liked").value(true))
                .andExpect(jsonPath("$.data.likeCount").value(1));
    }

    @Test
    @DisplayName("POST /posts/{id}/comments 发表评论")
    void comment() throws Exception {
        when(postService.comment(any(), eq(5L), eq("很有启发"))).thenReturn(new PostCommentDto(
                9L, 5L, 1L, "学习者1", "很有启发", LocalDateTime.now()));

        mockMvc.perform(post("/posts/5/comments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"很有启发\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").value("很有启发"));
    }

    @Test
    @DisplayName("DELETE /posts/{postId}/comments/{commentId} 删除评论")
    void deleteComment() throws Exception {
        mockMvc.perform(delete("/posts/5/comments/9"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }

    private PostDto samplePost() {
        return new PostDto(
                5L, 1L, "学习者1", "今天练习了泛型", 10L, "TypeScript 类型体操", "ONGOING",
                List.of(new PostDto.ImageDto(1L, "/api/posts/images/a.png", "image/png")),
                1, 0, 1, true, false, "ACTIVE", LocalDateTime.now());
    }
}
