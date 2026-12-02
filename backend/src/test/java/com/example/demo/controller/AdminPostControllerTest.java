package com.example.demo.controller;

import com.example.demo.dto.PageResult;
import com.example.demo.dto.PostDto;
import com.example.demo.service.PostService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminPostController.class)
class AdminPostControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PostService postService;

    @Test
    @DisplayName("GET /admin/posts 返回全部帖子（含已下架）")
    void list() throws Exception {
        when(postService.adminList(any(), anyInt(), anyInt()))
                .thenReturn(PageResult.of(List.of(post("REMOVED")), 1, 10, 1));

        mockMvc.perform(get("/admin/posts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].status").value("REMOVED"));
    }

    @Test
    @DisplayName("PUT /admin/posts/{id}/take-down 下架帖子")
    void takeDown() throws Exception {
        mockMvc.perform(put("/admin/posts/5/take-down"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }

    private PostDto post(String status) {
        return new PostDto(
                5L, 1L, "学习者1", "内容", null, null, null,
                List.of(), 0, 0, 0, false, false, status, LocalDateTime.now());
    }
}
