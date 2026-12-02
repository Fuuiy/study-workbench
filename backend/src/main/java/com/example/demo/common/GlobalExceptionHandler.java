package com.example.demo.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.format.DateTimeParseException;

/**
 * 把未捕获异常统一转成 Result 结构，并返回真实的 HTTP 状态码。
 * 参数/业务错误返回 400，未知路径 404，方法不支持 405，限流 429，其余 500；
 * 500 不回显原始异常信息，避免泄露内部实现与数据库细节。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final String INTERNAL_ERROR_MESSAGE = "服务器开小差了，请稍后重试";

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<Result<Void>> handleBusiness(BusinessException e) {
        log.warn("业务校验失败[{}]: {}", e.errorCode().code(), e.getMessage());
        return ResponseEntity.status(e.errorCode().status())
                .body(Result.error(e.errorCode(), e.getMessage()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Result<Void>> handleIllegalArgument(IllegalArgumentException e) {
        log.warn("参数校验失败: {}", e.getMessage());
        return ResponseEntity.badRequest().body(Result.error(ErrorCode.PARAM_INVALID, e.getMessage()));
    }

    @ExceptionHandler(RateLimitException.class)
    public ResponseEntity<Result<Void>> handleRateLimit(RateLimitException e) {
        log.warn("触发限流: {}", e.getMessage());
        return ResponseEntity.status(ErrorCode.RATE_LIMITED.status())
                .body(Result.error(ErrorCode.RATE_LIMITED, e.getMessage()));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Result<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        log.warn("参数格式错误: {}", e.getMessage());
        return ResponseEntity.badRequest()
                .body(Result.error(ErrorCode.PARAM_INVALID, "参数 " + e.getName() + " 格式不正确"));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<Result<Void>> handleMissingParameter(MissingServletRequestParameterException e) {
        log.warn("缺少必需参数: {}", e.getParameterName());
        return ResponseEntity.badRequest()
                .body(Result.error(ErrorCode.PARAM_INVALID, "缺少必需参数：" + e.getParameterName()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Result<Void>> handleUnreadableBody(HttpMessageNotReadableException e) {
        log.warn("请求体解析失败: {}", e.getMessage());
        return ResponseEntity.badRequest()
                .body(Result.error(ErrorCode.REQUEST_BODY_INVALID, "请求体格式不正确"));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Result<Void>> handleUploadTooLarge(MaxUploadSizeExceededException e) {
        log.warn("上传文件超过限制: {}", e.getMessage());
        return ResponseEntity.status(ErrorCode.PAYLOAD_TOO_LARGE.status())
                .body(Result.error(ErrorCode.PAYLOAD_TOO_LARGE,
                        "上传文件过大：单张图片不能超过 5MB，单次请求不能超过 50MB"));
    }

    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<Result<Void>> handleMultipart(MultipartException e) {
        log.warn("上传请求解析失败: {}", e.getMessage());
        return ResponseEntity.badRequest()
                .body(Result.error(ErrorCode.REQUEST_BODY_INVALID, "上传请求格式不正确"));
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<Result<Void>> handleMediaType(HttpMediaTypeNotSupportedException e) {
        log.warn("请求媒体类型不支持: {}", e.getMessage());
        return ResponseEntity.status(ErrorCode.MEDIA_TYPE_NOT_SUPPORTED.status())
                .body(Result.error(ErrorCode.MEDIA_TYPE_NOT_SUPPORTED,
                        "请求 Content-Type 不支持，发帖请使用 multipart/form-data"));
    }

    @ExceptionHandler(DateTimeParseException.class)
    public ResponseEntity<Result<Void>> handleDateParse(DateTimeParseException e) {
        log.warn("日期解析失败: {}", e.getMessage());
        return ResponseEntity.badRequest()
                .body(Result.error(ErrorCode.DATE_FORMAT_INVALID, "日期格式不正确，应为 yyyy-MM-dd"));
    }

    @ExceptionHandler({NoHandlerFoundException.class, NoResourceFoundException.class})
    public ResponseEntity<Result<Void>> handleNotFound(Exception e) {
        log.warn("请求路径不存在: {}", e.getMessage());
        return ResponseEntity.status(ErrorCode.PATH_NOT_FOUND.status())
                .body(Result.error(ErrorCode.PATH_NOT_FOUND, "请求的路径不存在"));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<Result<Void>> handleMethodNotSupported(HttpRequestMethodNotSupportedException e) {
        log.warn("请求方法不支持: {}", e.getMessage());
        return ResponseEntity.status(ErrorCode.METHOD_NOT_ALLOWED.status())
                .body(Result.error(ErrorCode.METHOD_NOT_ALLOWED, "请求方法不支持"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Void>> handle(Exception e) {
        log.error("请求处理失败", e);
        return ResponseEntity.status(ErrorCode.INTERNAL_ERROR.status())
                .body(Result.error(ErrorCode.INTERNAL_ERROR, INTERNAL_ERROR_MESSAGE));
    }
}
