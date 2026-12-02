package com.example.demo.common;

/**
 * 业务异常：携带具体 ErrorCode，由全局异常处理转成统一响应。
 * 继承 IllegalArgumentException，保持既有 catch (IllegalArgumentException) 逻辑与 400 语义不变。
 */
public class BusinessException extends IllegalArgumentException {

    private final ErrorCode errorCode;

    public BusinessException(ErrorCode errorCode) {
        super(errorCode.defaultMessage());
        this.errorCode = errorCode;
    }

    public BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public ErrorCode errorCode() {
        return errorCode;
    }
}
