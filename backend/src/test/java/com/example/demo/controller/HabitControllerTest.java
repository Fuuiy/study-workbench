package com.example.demo.controller;

import com.example.demo.common.BusinessException;
import com.example.demo.common.ErrorCode;
import com.example.demo.dto.HabitDto;
import com.example.demo.entity.Habit;
import com.example.demo.entity.HabitLog;
import com.example.demo.service.HabitService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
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
 * 习惯接口（/habits）MockMvc 测试，包含打卡与撤销打卡。
 */
@WebMvcTest(HabitController.class)
class HabitControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private HabitService habitService;

    @Test
    @DisplayName("GET /habits 返回含今日状态与本周坚持率的列表")
    void listHabits() throws Exception {
        HabitDto dto = new HabitDto(1L, "晨读", "DURATION", new BigDecimal("20"), "分钟", "DAILY",
                null, "#2f6f5e", "书", false, "DONE", new BigDecimal("20"), 3, 4, 75.0);
        when(habitService.listActive()).thenReturn(List.of(dto));

        mockMvc.perform(get("/habits"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data[0].name").value("晨读"))
                .andExpect(jsonPath("$.data[0].todayStatus").value("DONE"))
                .andExpect(jsonPath("$.data[0].weekDone").value(3))
                .andExpect(jsonPath("$.data[0].weekExpected").value(4))
                .andExpect(jsonPath("$.data[0].weekAdherence").value(75.0));
    }

    @Test
    @DisplayName("POST /habits 新建习惯并回填 id")
    void createHabit() throws Exception {
        when(habitService.save(any(Habit.class))).thenAnswer(invocation -> {
            Habit habit = invocation.getArgument(0);
            habit.setId(1L);
            return habit;
        });

        mockMvc.perform(post("/habits")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"晨读\",\"frequencyType\":\"DAILY\"}"))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.name").value("晨读"));

        verify(habitService).save(any(Habit.class));
    }

    @Test
    @DisplayName("POST /habits 名称为空时返回统一错误结构")
    void createHabitRejectsBlankName() throws Exception {
        when(habitService.save(any(Habit.class)))
                .thenThrow(new BusinessException(ErrorCode.HABIT_NAME_REQUIRED, "习惯名称不能为空"));

        mockMvc.perform(post("/habits")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(jsonPath("$.code").value(22001))
                .andExpect(jsonPath("$.message").value("习惯名称不能为空"));
    }

    @Test
    @DisplayName("PUT /habits/{id} 把路径 id 写入请求体")
    void updateHabitUsesPathId() throws Exception {
        when(habitService.save(any(Habit.class))).thenAnswer(invocation -> invocation.getArgument(0));

        mockMvc.perform(put("/habits/9")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"更新后的习惯\"}"))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.id").value(9));

        ArgumentCaptor<Habit> captor = ArgumentCaptor.forClass(Habit.class);
        verify(habitService).save(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo(9L);
    }

    @Test
    @DisplayName("DELETE /habits/{id} 归档习惯")
    void archiveHabit() throws Exception {
        mockMvc.perform(delete("/habits/3"))
                .andExpect(jsonPath("$.code").value(0));

        verify(habitService).archive(3L);
    }

    @Test
    @DisplayName("POST /habits/{id}/logs 打卡返回打卡记录")
    void logHabit() throws Exception {
        when(habitService.log(eq(3L), any(HabitLog.class))).thenAnswer(invocation -> {
            HabitLog log = invocation.getArgument(1);
            log.setId(10L);
            log.setHabitId(3L);
            return log;
        });

        mockMvc.perform(post("/habits/3/logs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"logDate\":\"2026-12-01\",\"status\":\"SKIPPED\",\"note\":\"太忙\"}"))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.id").value(10))
                .andExpect(jsonPath("$.data.status").value("SKIPPED"))
                .andExpect(jsonPath("$.data.note").value("太忙"));
    }

    @Test
    @DisplayName("DELETE /habits/{id}/logs 支持指定日期")
    void removeLogWithDate() throws Exception {
        mockMvc.perform(delete("/habits/3/logs").param("date", "2026-12-01"))
                .andExpect(jsonPath("$.code").value(0));

        verify(habitService).removeLog(3L, "2026-12-01");
    }

    @Test
    @DisplayName("DELETE /habits/{id}/logs 不传日期时由服务层按今天处理")
    void removeLogWithoutDate() throws Exception {
        mockMvc.perform(delete("/habits/3/logs"))
                .andExpect(jsonPath("$.code").value(0));

        verify(habitService).removeLog(3L, null);
    }
}
