package com.example.demo.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 日期时间统一按秒级 ISO 格式返回，创建与读取的响应格式保持一致。
 */
class JacksonConfigTest {

    @Test
    @DisplayName("LocalDateTime 序列化为 yyyy-MM-ddTHH:mm:ss")
    void serializesDateTimeToSeconds() throws Exception {
        Jackson2ObjectMapperBuilder builder = new Jackson2ObjectMapperBuilder();
        new JacksonConfig().localDateTimeCustomizer().customize(builder);
        ObjectMapper mapper = builder.build();

        String json = mapper.writeValueAsString(LocalDateTime.of(2026, 12, 2, 9, 8, 7, 123_456_789));

        assertThat(json).isEqualTo("\"2026-12-02T09:08:07\"");
    }
}
