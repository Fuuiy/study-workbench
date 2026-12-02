package com.example.demo.common;

/**
 * 触发限流或账号锁定：由全局异常处理返回 HTTP 429。
 */
public class RateLimitException extends RuntimeException {

    public RateLimitException(String message) {
        super(message);
    }
}
