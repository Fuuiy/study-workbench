package com.example.demo.common;

/**
 * 统一响应体：code 为 0 表示成功，非 0 为业务错误码。
 * HTTP 状态码由调用方按 {@link ErrorCode#status()} 设置，与 code 分离。
 */
public record Result<T>(int code, String message, T data) {

    public static <T> Result<T> ok(T data) {
        return new Result<>(0, "ok", data);
    }

    /**
     * 失败响应：code 取业务错误码，HTTP 状态由调用方设置。
     */
    public static <T> Result<T> error(ErrorCode errorCode, String message) {
        return new Result<>(errorCode.code(), message, null);
    }
}
