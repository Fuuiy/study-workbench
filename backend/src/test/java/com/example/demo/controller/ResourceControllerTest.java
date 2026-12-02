package com.example.demo.controller;

import com.example.demo.entity.Resource;
import com.example.demo.mapper.ResourceMapper;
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
 * 资料库接口（/resources）MockMvc 测试。
 */
@WebMvcTest(ResourceController.class)
class ResourceControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ResourceMapper resourceMapper;

    @Test
    @DisplayName("GET /resources 按分类过滤并返回列表")
    void listResources() throws Exception {
        Resource resource = resource(1L, "《认知觉醒》", "BOOK");
        when(resourceMapper.selectList(any())).thenReturn(List.of(resource));

        mockMvc.perform(get("/resources").param("category", "BOOK"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data[0].title").value("《认知觉醒》"))
                .andExpect(jsonPath("$.data[0].category").value("BOOK"));
    }

    @Test
    @DisplayName("GET /resources 非法分类返回参数错误")
    void listRejectsInvalidCategory() throws Exception {
        mockMvc.perform(get("/resources").param("category", "WORK"))
                .andExpect(jsonPath("$.code").value(10002))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("category 取值不合法")));

        verify(resourceMapper, never()).selectList(any());
    }

    @Test
    @DisplayName("POST /resources 标题为空时拒绝保存")
    void createRejectsBlankTitle() throws Exception {
        mockMvc.perform(post("/resources")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\" \"}"))
                .andExpect(jsonPath("$.code").value(23001))
                .andExpect(jsonPath("$.message").value("资料标题不能为空"));

        verify(resourceMapper, never()).insert(any(Resource.class));
    }

    @Test
    @DisplayName("POST /resources 补齐默认分类与创建时间")
    void createAppliesDefaults() throws Exception {
        mockMvc.perform(post("/resources")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"  播客灵感  \",\"tags\":\"播客\"}"))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.title").value("播客灵感"))
                .andExpect(jsonPath("$.data.category").value("NOTE"))
                .andExpect(jsonPath("$.data.createdAt").isNotEmpty());

        ArgumentCaptor<Resource> captor = ArgumentCaptor.forClass(Resource.class);
        verify(resourceMapper).insert(captor.capture());
        assertThat(captor.getValue().getId()).isNull();
    }

    @Test
    @DisplayName("PUT /resources/{id} 资料不存在时返回错误")
    void updateRejectsMissingResource() throws Exception {
        when(resourceMapper.selectById(9L)).thenReturn(null);

        mockMvc.perform(put("/resources/9")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"更新\"}"))
                .andExpect(jsonPath("$.code").value(23000))
                .andExpect(jsonPath("$.message").value("资料不存在"));
    }

    @Test
    @DisplayName("PUT /resources/{id} 保留原始创建时间")
    void updateKeepsCreatedAt() throws Exception {
        LocalDateTime createdAt = LocalDate.now().minusDays(3).atStartOfDay();
        Resource existing = resource(4L, "旧标题", "NOTE");
        existing.setCreatedAt(createdAt);
        when(resourceMapper.selectById(4L)).thenReturn(existing);

        mockMvc.perform(put("/resources/4")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"新标题\",\"category\":\"MISTAKE\"}"))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.id").value(4))
                .andExpect(jsonPath("$.data.title").value("新标题"))
                .andExpect(jsonPath("$.data.category").value("MISTAKE"));

        ArgumentCaptor<Resource> captor = ArgumentCaptor.forClass(Resource.class);
        verify(resourceMapper).updateById(captor.capture());
        assertThat(captor.getValue().getCreatedAt()).isEqualTo(createdAt);
    }

    @Test
    @DisplayName("DELETE /resources/{id} 调用删除")
    void deleteResource() throws Exception {
        when(resourceMapper.selectById(7L)).thenReturn(resource(7L, "待删除", "NOTE"));

        mockMvc.perform(delete("/resources/7"))
                .andExpect(jsonPath("$.code").value(0));

        verify(resourceMapper).deleteById(7L);
    }

    @Test
    @DisplayName("DELETE /resources/{id} 资料不存在时返回参数错误")
    void deleteMissingResource() throws Exception {
        when(resourceMapper.selectById(8L)).thenReturn(null);

        mockMvc.perform(delete("/resources/8"))
                .andExpect(jsonPath("$.code").value(23000))
                .andExpect(jsonPath("$.message").value("资料不存在"));
    }

    @Test
    @DisplayName("POST /resources 只接受 http/https 链接")
    void createRejectsNonHttpUrl() throws Exception {
        mockMvc.perform(post("/resources")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"危险链接\",\"url\":\"javascript:alert(1)\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(23002))
                .andExpect(jsonPath("$.message").value("资料链接仅支持 http / https 网址"));

        verify(resourceMapper, never()).insert(any(Resource.class));
    }

    @Test
    @DisplayName("POST /resources 接受 https 链接")
    void createAcceptsHttpsUrl() throws Exception {
        mockMvc.perform(post("/resources")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"课程\",\"url\":\"https://spring.io/projects/spring-boot\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(resourceMapper).insert(any(Resource.class));
    }

    private Resource resource(long id, String title, String category) {
        Resource resource = new Resource();
        resource.setId(id);
        resource.setTitle(title);
        resource.setCategory(category);
        return resource;
    }
}
