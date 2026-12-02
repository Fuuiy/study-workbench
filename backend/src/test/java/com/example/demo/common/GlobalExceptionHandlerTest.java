package com.example.demo.common;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.NoHandlerFoundException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 全局异常处理：状态码归位，且 500 不回显原始异常信息。
 */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    @DisplayName("参数错误返回 HTTP 400")
    void illegalArgumentReturnsBadRequest() {
        ResponseEntity<Result<Void>> response = handler.handleIllegalArgument(
                new IllegalArgumentException("标题不能为空"));

        assertThat(response.getStatusCode().value()).isEqualTo(400);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo(10000);
        assertThat(response.getBody().message()).isEqualTo("标题不能为空");
    }

    @Test
    @DisplayName("限流返回 HTTP 429")
    void rateLimitReturnsTooManyRequests() {
        ResponseEntity<Result<Void>> response = handler.handleRateLimit(
                new RateLimitException("登录尝试过于频繁，请稍后再试"));

        assertThat(response.getStatusCode().value()).isEqualTo(429);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo(11009);
    }

    @Test
    @DisplayName("未知路径返回 HTTP 404")
    void noHandlerReturnsNotFound() {
        ResponseEntity<Result<Void>> response = handler.handleNotFound(
                new NoHandlerFoundException("GET", "/nope", new HttpHeaders()));

        assertThat(response.getStatusCode().value()).isEqualTo(404);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo(30000);
    }

    @Test
    @DisplayName("方法不支持返回 HTTP 405")
    void methodNotSupportedReturns405() {
        ResponseEntity<Result<Void>> response = handler.handleMethodNotSupported(
                new HttpRequestMethodNotSupportedException("PUT"));

        assertThat(response.getStatusCode().value()).isEqualTo(405);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo(30001);
    }

    @Test
    @DisplayName("上传超限返回 HTTP 413")
    void uploadTooLargeReturns413() {
        ResponseEntity<Result<Void>> response = handler.handleUploadTooLarge(
                new MaxUploadSizeExceededException(50L * 1024 * 1024));

        assertThat(response.getStatusCode().value()).isEqualTo(413);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo(30003);
    }

    @Test
    @DisplayName("媒体类型不支持返回 HTTP 415")
    void unsupportedMediaTypeReturns415() {
        ResponseEntity<Result<Void>> response = handler.handleMediaType(
                new HttpMediaTypeNotSupportedException("application/json"));

        assertThat(response.getStatusCode().value()).isEqualTo(415);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo(30002);
    }

    @Test
    @DisplayName("未预期异常返回通用文案，不回显原始信息")
    void unexpectedExceptionHidesDetails() {
        ResponseEntity<Result<Void>> response = handler.handle(
                new IllegalStateException("jdbc:mysql://localhost password=secret"));

        assertThat(response.getStatusCode().value()).isEqualTo(500);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo(50000);
        assertThat(response.getBody().message()).doesNotContain("password").doesNotContain("jdbc");
    }

    @Test
    @DisplayName("业务异常输出对应业务错误码与 HTTP 状态")
    void businessExceptionKeepsCodeAndStatus() {
        ResponseEntity<Result<Void>> response = handler.handleBusiness(
                new BusinessException(ErrorCode.TASK_NOT_FOUND, "任务不存在"));

        assertThat(response.getStatusCode().value()).isEqualTo(400);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo(20000);
        assertThat(response.getBody().message()).isEqualTo("任务不存在");
        assertThat(response.getBody().data()).isNull();
    }
}
