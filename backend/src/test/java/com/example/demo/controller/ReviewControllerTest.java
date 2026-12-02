package com.example.demo.controller;

import com.example.demo.dto.ReviewSummaryDto;
import com.example.demo.entity.Review;
import com.example.demo.service.ReviewService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 复盘接口（/reviews）MockMvc 测试：列表、自动摘要、保存、更新、删除。
 */
@WebMvcTest(ReviewController.class)
class ReviewControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ReviewService reviewService;

    @Test
    @DisplayName("GET /reviews 返回指定类型的复盘列表")
    void listReviews() throws Exception {
        Review review = new Review();
        review.setId(1L);
        review.setType("WEEK");
        when(reviewService.list("WEEK")).thenReturn(List.of(review));

        mockMvc.perform(get("/reviews").param("type", "WEEK"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].type").value("WEEK"));
    }

    @Test
    @DisplayName("GET /reviews/summary 把 type/date 传给服务层并返回摘要")
    void reviewSummary() throws Exception {
        ReviewSummaryDto summary = new ReviewSummaryDto("WEEK",
                LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 6),
                6, 4, 180, 5, 7, 1, 0);
        when(reviewService.summary("WEEK", LocalDate.of(2026, 12, 1))).thenReturn(summary);

        mockMvc.perform(get("/reviews/summary")
                        .param("type", "WEEK")
                        .param("date", "2026-12-01"))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.type").value("WEEK"))
                .andExpect(jsonPath("$.data.periodStart").value("2026-11-30"))
                .andExpect(jsonPath("$.data.periodEnd").value("2026-12-06"))
                .andExpect(jsonPath("$.data.plannedTasks").value(6))
                .andExpect(jsonPath("$.data.completedTasks").value(4))
                .andExpect(jsonPath("$.data.studyMinutes").value(180))
                .andExpect(jsonPath("$.data.habitDone").value(5))
                .andExpect(jsonPath("$.data.habitExpected").value(7))
                .andExpect(jsonPath("$.data.overdueTasks").value(1))
                .andExpect(jsonPath("$.data.cancelledTasks").value(0));
    }

    @Test
    @DisplayName("POST /reviews 保存复盘并返回 id")
    void saveReview() throws Exception {
        when(reviewService.save(any(Review.class))).thenAnswer(invocation -> {
            Review review = invocation.getArgument(0);
            review.setId(11L);
            return review;
        });

        mockMvc.perform(post("/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"DAY\",\"wins\":\"读完第二章\",\"mood\":4}"))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.id").value(11))
                .andExpect(jsonPath("$.data.type").value("DAY"))
                .andExpect(jsonPath("$.data.wins").value("读完第二章"));
    }

    @Test
    @DisplayName("POST /reviews 请求体为 JSON null 返回 400 而非 500")
    void saveWithNullBodyReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("null"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001))
                .andExpect(jsonPath("$.message").value("请求体不能为空"));
    }

    @Test
    @DisplayName("PUT /reviews/{id} 调用更新并回填路径 id")
    void updateReview() throws Exception {
        when(reviewService.update(eq(5L), any(Review.class))).thenAnswer(invocation -> {
            Review review = invocation.getArgument(1);
            review.setId(5L);
            return review;
        });

        mockMvc.perform(put("/reviews/5")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"DAY\",\"blockers\":\"刷手机\"}"))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.id").value(5))
                .andExpect(jsonPath("$.data.blockers").value("刷手机"));
    }

    @Test
    @DisplayName("DELETE /reviews/{id} 调用删除")
    void deleteReview() throws Exception {
        mockMvc.perform(delete("/reviews/8"))
                .andExpect(jsonPath("$.code").value(0));

        verify(reviewService).delete(8L);
    }
}
