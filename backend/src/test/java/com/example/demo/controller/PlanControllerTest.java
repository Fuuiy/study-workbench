package com.example.demo.controller;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.example.demo.entity.Plan;
import com.example.demo.entity.Task;
import com.example.demo.mapper.PlanMapper;
import com.example.demo.mapper.TaskMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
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
 * 计划接口（/plans）MockMvc 测试：默认值、进度边界、删除时解除任务关联。
 */
@WebMvcTest(PlanController.class)
class PlanControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PlanMapper planMapper;

    @MockBean
    private TaskMapper taskMapper;

    /**
     * MVC 切片没有 MyBatis 上下文，Lambda 条件无法解析列名，这里手动初始化实体元数据。
     */
    @BeforeAll
    static void initMybatisPlusTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("com.example.demo.mapper.TaskMapper");
        TableInfoHelper.initTableInfo(assistant, Task.class);
        TableInfoHelper.initTableInfo(assistant, Plan.class);
    }

    @Test
    @DisplayName("GET /plans 按 kind 查询并返回列表")
    void listPlans() throws Exception {
        Plan plan = plan(1L, "STUDY", "Spring 认证备考", 40);
        when(planMapper.selectList(any())).thenReturn(List.of(plan));

        mockMvc.perform(get("/plans").param("kind", "STUDY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data[0].id").value(1))
                .andExpect(jsonPath("$.data[0].title").value("Spring 认证备考"))
                .andExpect(jsonPath("$.data[0].kind").value("STUDY"));
    }

    @Test
    @DisplayName("GET /plans 非法 kind 返回参数错误")
    void listRejectsInvalidKind() throws Exception {
        mockMvc.perform(get("/plans").param("kind", "WORK"))
                .andExpect(jsonPath("$.code").value(10002))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("kind 取值不合法")));

        verify(planMapper, never()).selectList(any());
    }

    @Test
    @DisplayName("POST /plans 标题为空时拒绝保存")
    void createRejectsBlankTitle() throws Exception {
        mockMvc.perform(post("/plans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"  \"}"))
                .andExpect(jsonPath("$.code").value(21001))
                .andExpect(jsonPath("$.message").value("计划标题不能为空"));

        verify(planMapper, never()).insert(any(Plan.class));
    }

    @Test
    @DisplayName("POST /plans 每周投入小时不能为负数")
    void createRejectsNegativeWeeklyHours() throws Exception {
        mockMvc.perform(post("/plans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"计划\",\"weeklyHours\":-1}"))
                .andExpect(jsonPath("$.code").value(21002))
                .andExpect(jsonPath("$.message").value("每周投入小时不能为负数"));
    }

    @Test
    @DisplayName("POST /plans 补齐默认值并把进度限制在 0-100")
    void createAppliesDefaultsAndClampsProgress() throws Exception {
        mockMvc.perform(post("/plans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"  读书计划  \",\"progress\":150}"))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.title").value("读书计划"))
                .andExpect(jsonPath("$.data.kind").value("STUDY"))
                .andExpect(jsonPath("$.data.category").value("OTHER"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.progress").value(100))
                .andExpect(jsonPath("$.data.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.data.updatedAt").isNotEmpty());

        ArgumentCaptor<Plan> captor = ArgumentCaptor.forClass(Plan.class);
        verify(planMapper).insert(captor.capture());
        assertThat(captor.getValue().getId()).isNull();
    }

    @Test
    @DisplayName("POST /plans 负进度归零")
    void createClampsNegativeProgress() throws Exception {
        mockMvc.perform(post("/plans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"写作计划\",\"progress\":-5}"))
                .andExpect(jsonPath("$.data.progress").value(0));
    }

    @Test
    @DisplayName("PUT /plans/{id} 计划不存在时返回错误")
    void updateRejectsMissingPlan() throws Exception {
        when(planMapper.selectById(9L)).thenReturn(null);

        mockMvc.perform(put("/plans/9")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"更新\"}"))
                .andExpect(jsonPath("$.code").value(21000))
                .andExpect(jsonPath("$.message").value("计划不存在"));
    }

    @Test
    @DisplayName("PUT /plans/{id} 保留创建时间并刷新更新时间")
    void updateKeepsCreatedAt() throws Exception {
        LocalDateTime createdAt = LocalDate.now().minusDays(7).atStartOfDay();
        Plan existing = plan(5L, "STUDY", "旧标题", 10);
        existing.setCreatedAt(createdAt);
        when(planMapper.selectById(5L)).thenReturn(existing);

        mockMvc.perform(put("/plans/5")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"新标题\",\"progress\":-3}"))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.id").value(5))
                .andExpect(jsonPath("$.data.title").value("新标题"))
                .andExpect(jsonPath("$.data.progress").value(0))
                .andExpect(jsonPath("$.data.updatedAt").isNotEmpty());

        ArgumentCaptor<Plan> captor = ArgumentCaptor.forClass(Plan.class);
        verify(planMapper).updateById(captor.capture());
        assertThat(captor.getValue().getCreatedAt()).isEqualTo(createdAt);
    }

    @Test
    @DisplayName("DELETE /plans/{id} 删除计划并解除任务关联")
    void deletePlanUnlinksTasks() throws Exception {
        when(planMapper.selectById(6L)).thenReturn(plan(6L, "STUDY", "待删除", 10));

        mockMvc.perform(delete("/plans/6"))
                .andExpect(jsonPath("$.code").value(0));

        verify(planMapper).deleteById(6L);
        verify(taskMapper).update(isNull(), any());
    }

    @Test
    @DisplayName("DELETE /plans/{id} 计划不存在时返回参数错误")
    void deleteMissingPlan() throws Exception {
        when(planMapper.selectById(7L)).thenReturn(null);

        mockMvc.perform(delete("/plans/7"))
                .andExpect(jsonPath("$.code").value(21000))
                .andExpect(jsonPath("$.message").value("计划不存在"));

        verify(taskMapper, never()).update(isNull(), any());
    }

    private Plan plan(long id, String kind, String title, int progress) {
        Plan plan = new Plan();
        plan.setId(id);
        plan.setKind(kind);
        plan.setTitle(title);
        plan.setProgress(progress);
        return plan;
    }
}
