package com.example.demo.controller;

import com.example.demo.entity.Plan;
import com.example.demo.entity.Task;
import com.example.demo.mapper.PlanMapper;
import com.example.demo.mapper.TaskMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 任务接口（/tasks）MockMvc 测试：视图过滤、默认值补齐、顺延与异常响应。
 * 使用真实 Controller + 全局异常处理，Mapper 用 mock 替代数据库。
 */
@WebMvcTest(TaskController.class)
class TaskControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private TaskMapper taskMapper;

    @MockBean
    private PlanMapper planMapper;

    @Test
    @DisplayName("GET /tasks?view=today 只返回今天未完成未取消的任务，进行中优先")
    void listTodayViewFiltersAndSorts() throws Exception {
        LocalDate today = LocalDate.now();
        Task done = task(1L, "DONE", today, null, "HIGH", false);
        Task doing = task(3L, "DOING", today, null, "MEDIUM", true);
        Task todo = task(2L, "TODO", today, null, "LOW", false);
        Task yesterday = task(4L, "TODO", today.minusDays(1), null, "HIGH", false);
        when(taskMapper.selectList(any())).thenReturn(List.of(done, doing, todo, yesterday));

        mockMvc.perform(get("/tasks").param("view", "today"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].id").value(3))
                .andExpect(jsonPath("$.data[1].id").value(2))
                .andExpect(jsonPath("$.data[0].overdue").value(false));
    }

    @Test
    @DisplayName("GET /tasks?view=overdue 只返回截止日期已过的未完成任务")
    void listOverdueViewFilters() throws Exception {
        LocalDate today = LocalDate.now();
        Task overdue = task(1L, "TODO", null, today.minusDays(1), "HIGH", false);
        Task done = task(2L, "DONE", null, today.minusDays(1), "HIGH", false);
        Task cancelled = task(3L, "CANCELLED", null, today.minusDays(1), "HIGH", false);
        when(taskMapper.selectList(any())).thenReturn(List.of(overdue, done, cancelled));

        mockMvc.perform(get("/tasks").param("view", "overdue"))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(1))
                .andExpect(jsonPath("$.data[0].overdue").value(true));
    }

    @Test
    @DisplayName("GET /tasks?view=inbox 只返回没有计划日期的未取消任务")
    void listInboxViewFilters() throws Exception {
        Task inbox = task(1L, "TODO", null, null, "HIGH", false);
        Task cancelled = task(2L, "CANCELLED", null, null, "HIGH", false);
        Task planned = task(3L, "TODO", LocalDate.now(), null, "HIGH", false);
        when(taskMapper.selectList(any())).thenReturn(List.of(inbox, cancelled, planned));

        mockMvc.perform(get("/tasks").param("view", "inbox"))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(1));
    }

    @Test
    @DisplayName("GET /tasks?view=xxx 非法视图返回参数错误")
    void listRejectsUnknownView() throws Exception {
        mockMvc.perform(get("/tasks").param("view", "unknown"))
                .andExpect(jsonPath("$.code").value(10002))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("view 取值不合法")));

        verify(taskMapper, never()).selectList(any());
    }

    @Test
    @DisplayName("POST /tasks 名称为空时返回 HTTP 400 且不入库")
    void createRejectsBlankName() throws Exception {
        mockMvc.perform(post("/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(20001))
                .andExpect(jsonPath("$.message").value("任务名称不能为空"));

        verify(taskMapper, never()).insert(any(Task.class));
    }

    @Test
    @DisplayName("POST /tasks 非法状态返回参数错误")
    void createRejectsInvalidStatus() throws Exception {
        mockMvc.perform(post("/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"任务\",\"status\":\"UNKNOWN\"}"))
                .andExpect(jsonPath("$.code").value(10002))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("任务状态 取值不合法")));

        verify(taskMapper, never()).insert(any(Task.class));
    }

    @Test
    @DisplayName("POST /tasks 关联计划不存在时返回参数错误")
    void createRejectsMissingPlan() throws Exception {
        when(planMapper.selectById(99L)).thenReturn(null);

        mockMvc.perform(post("/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"任务\",\"planId\":99}"))
                .andExpect(jsonPath("$.code").value(20002))
                .andExpect(jsonPath("$.message").value("关联计划不存在"));

        verify(taskMapper, never()).insert(any(Task.class));
    }

    @Test
    @DisplayName("POST /tasks 关联计划存在时正常创建")
    void createAcceptsExistingPlan() throws Exception {
        Plan plan = new Plan();
        plan.setId(5L);
        when(planMapper.selectById(5L)).thenReturn(plan);

        mockMvc.perform(post("/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"任务\",\"planId\":5}"))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.planId").value(5));

        verify(taskMapper).insert(any(Task.class));
    }

    @Test
    @DisplayName("POST /tasks 补齐默认字段并返回创建结果")
    void createAppliesDefaults() throws Exception {
        mockMvc.perform(post("/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"  看书  \"}"))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.name").value("看书"))
                .andExpect(jsonPath("$.data.type").value("STUDY"))
                .andExpect(jsonPath("$.data.subject").value("未分类"))
                .andExpect(jsonPath("$.data.priority").value("MEDIUM"))
                .andExpect(jsonPath("$.data.energy").value("MEDIUM"))
                .andExpect(jsonPath("$.data.status").value("TODO"))
                .andExpect(jsonPath("$.data.estimatedMinutes").value(25))
                .andExpect(jsonPath("$.data.actualMinutes").value(0))
                .andExpect(jsonPath("$.data.isFocus").value(false))
                .andExpect(jsonPath("$.data.postponedCount").value(0))
                .andExpect(jsonPath("$.data.completedAt").value(nullValue()));

        ArgumentCaptor<Task> captor = ArgumentCaptor.forClass(Task.class);
        verify(taskMapper).insert(captor.capture());
        Task inserted = captor.getValue();
        assertThat(inserted.getId()).isNull();
        assertThat(inserted.getCreatedAt()).isNotNull();
        assertThat(inserted.getName()).isEqualTo("看书");
    }

    @Test
    @DisplayName("POST /tasks 状态为 DONE 时自动补完成时间")
    void createDoneSetsCompletedAt() throws Exception {
        mockMvc.perform(post("/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"完成任务\",\"status\":\"DONE\",\"actualMinutes\":35}"))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("DONE"))
                .andExpect(jsonPath("$.data.actualMinutes").value(35))
                .andExpect(jsonPath("$.data.completedAt").isNotEmpty());
    }

    @Test
    @DisplayName("PUT /tasks/{id} 任务不存在时返回错误信息")
    void updateRejectsMissingTask() throws Exception {
        when(taskMapper.selectById(9L)).thenReturn(null);

        mockMvc.perform(put("/tasks/9")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"更新\"}"))
                .andExpect(jsonPath("$.code").value(20000))
                .andExpect(jsonPath("$.message").value("任务不存在"));
    }

    @Test
    @DisplayName("PUT /tasks/{id} 保留创建时间与顺延次数")
    void updateKeepsImmutableFields() throws Exception {
        LocalDateTime createdAt = LocalDate.now().minusDays(5).atStartOfDay();
        Task existing = task(5L, "TODO", LocalDate.now(), null, "MEDIUM", false);
        existing.setCreatedAt(createdAt);
        existing.setPostponedCount(5);
        when(taskMapper.selectById(5L)).thenReturn(existing);

        mockMvc.perform(put("/tasks/5")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"更新任务\",\"postponedCount\":99}"))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.id").value(5))
                .andExpect(jsonPath("$.data.name").value("更新任务"))
                .andExpect(jsonPath("$.data.postponedCount").value(5))
                .andExpect(jsonPath("$.data.createdAt").isNotEmpty());

        ArgumentCaptor<Task> captor = ArgumentCaptor.forClass(Task.class);
        verify(taskMapper).updateById(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo(5L);
        assertThat(captor.getValue().getCreatedAt()).isEqualTo(createdAt);
        assertThat(captor.getValue().getPostponedCount()).isEqualTo(5);
    }

    @Test
    @DisplayName("POST /tasks/{id}/postpone 改计划日期并累计顺延次数")
    void postponeMovesTaskAndCounts() throws Exception {
        Task existing = task(6L, "DONE", LocalDate.now(), null, "MEDIUM", false);
        existing.setCompletedAt(LocalDateTime.now());
        existing.setPostponedCount(2);
        when(taskMapper.selectById(6L)).thenReturn(existing);

        mockMvc.perform(post("/tasks/6/postpone").param("to", "2026-12-05"))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.plannedDate").value("2026-12-05"))
                .andExpect(jsonPath("$.data.postponedCount").value(3))
                .andExpect(jsonPath("$.data.status").value("TODO"))
                .andExpect(jsonPath("$.data.completedAt").value(nullValue()));
    }

    @Test
    @DisplayName("POST /tasks/{id}/postpone 不传日期时默认顺延到今天")
    void postponeDefaultsToToday() throws Exception {
        Task existing = task(7L, "TODO", LocalDate.now().minusDays(3), null, "MEDIUM", false);
        existing.setPostponedCount(0);
        when(taskMapper.selectById(7L)).thenReturn(existing);

        mockMvc.perform(post("/tasks/7/postpone"))
                .andExpect(jsonPath("$.data.plannedDate").value(LocalDate.now().toString()))
                .andExpect(jsonPath("$.data.postponedCount").value(1));
    }

    @Test
    @DisplayName("DELETE /tasks/{id} 调用删除并返回成功")
    void deleteTask() throws Exception {
        when(taskMapper.selectById(8L)).thenReturn(task(8L, "TODO", null, null, "MEDIUM", false));

        mockMvc.perform(delete("/tasks/8"))
                .andExpect(jsonPath("$.code").value(0));

        verify(taskMapper).deleteById(8L);
    }

    @Test
    @DisplayName("DELETE /tasks/{id} 任务不存在时返回参数错误")
    void deleteMissingTask() throws Exception {
        when(taskMapper.selectById(99L)).thenReturn(null);

        mockMvc.perform(delete("/tasks/99"))
                .andExpect(jsonPath("$.code").value(20000))
                .andExpect(jsonPath("$.message").value("任务不存在"));
    }

    private Task task(long id, String status, LocalDate plannedDate, LocalDate dueDate,
                      String priority, boolean focus) {
        Task task = new Task();
        task.setId(id);
        task.setName("任务" + id);
        task.setStatus(status);
        task.setPlannedDate(plannedDate);
        task.setDueDate(dueDate);
        task.setPriority(priority);
        task.setIsFocus(focus);
        return task;
    }
}
