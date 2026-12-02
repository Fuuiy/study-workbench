package com.example.demo.common;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 容器级错误兜底：进入 Spring MVC 之前的异常或错误转发（ERROR dispatch）也会落到 /error。
 * 这里统一输出 Result 结构与业务错误码，避免出现 Spring Boot 默认的 {timestamp,status,error,path}。
 */
@RestController
public class ApiErrorController implements ErrorController {

    @RequestMapping("${server.error.path:${error.path:/error}}")
    public ResponseEntity<Result<Void>> error(HttpServletRequest request) {
        Object attribute = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        int status = attribute instanceof Integer code ? code : HttpStatus.NOT_FOUND.value();
        if (status < 400 || status > 599) {
            status = HttpStatus.INTERNAL_SERVER_ERROR.value();
        }
        ErrorCode errorCode = errorCodeOf(status);
        return ResponseEntity.status(status).body(Result.error(errorCode, messageOf(errorCode)));
    }

    private ErrorCode errorCodeOf(int status) {
        return switch (status) {
            case 400 -> ErrorCode.PARAM_INVALID;
            case 401 -> ErrorCode.NOT_LOGGED_IN;
            case 403 -> ErrorCode.FORBIDDEN;
            case 404 -> ErrorCode.PATH_NOT_FOUND;
            case 405 -> ErrorCode.METHOD_NOT_ALLOWED;
            case 413 -> ErrorCode.PAYLOAD_TOO_LARGE;
            case 415 -> ErrorCode.MEDIA_TYPE_NOT_SUPPORTED;
            case 429 -> ErrorCode.RATE_LIMITED;
            default -> status >= 500 ? ErrorCode.INTERNAL_ERROR : ErrorCode.PARAM_INVALID;
        };
    }

    private String messageOf(ErrorCode errorCode) {
        return switch (errorCode) {
            case PARAM_INVALID -> "请求参数不正确";
            case NOT_LOGGED_IN -> "未登录或登录已过期";
            case FORBIDDEN -> "需要管理员权限";
            case PATH_NOT_FOUND -> "请求的路径不存在";
            case METHOD_NOT_ALLOWED -> "请求方法不支持";
            case PAYLOAD_TOO_LARGE -> "上传文件过大";
            case MEDIA_TYPE_NOT_SUPPORTED -> "请求 Content-Type 不支持";
            case RATE_LIMITED -> "请求过于频繁，请稍后再试";
            default -> ErrorCode.INTERNAL_ERROR.defaultMessage();
        };
    }
}
