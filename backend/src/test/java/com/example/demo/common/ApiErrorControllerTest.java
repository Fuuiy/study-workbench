package com.example.demo.common;

import jakarta.servlet.RequestDispatcher;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 容器级错误兜底：无论是否进入 Spring MVC，都输出统一 Result 结构。
 */
class ApiErrorControllerTest {

    private final ApiErrorController controller = new ApiErrorController();

    @Test
    @DisplayName("错误转发按原 HTTP 状态返回统一结构")
    void forwardsOriginalStatus() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(RequestDispatcher.ERROR_STATUS_CODE, 404);

        ResponseEntity<Result<Void>> response = controller.error(request);

        assertThat(response.getStatusCode().value()).isEqualTo(404);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo(30000);
        assertThat(response.getBody().message()).isEqualTo("请求的路径不存在");
        assertThat(response.getBody().data()).isNull();
    }

    @Test
    @DisplayName("直接访问 /error 返回 404")
    void directAccessReturnsNotFound() {
        ResponseEntity<Result<Void>> response = controller.error(new MockHttpServletRequest());

        assertThat(response.getStatusCode().value()).isEqualTo(404);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo(30000);
    }

    @Test
    @DisplayName("异常状态码归一化为 500，且不回显内部信息")
    void abnormalStatusFallsBackTo500() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(RequestDispatcher.ERROR_STATUS_CODE, 200);

        ResponseEntity<Result<Void>> response = controller.error(request);

        assertThat(response.getStatusCode().value()).isEqualTo(500);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo(50000);
        assertThat(response.getBody().message()).isEqualTo("服务器开小差了，请稍后重试");
    }
}
