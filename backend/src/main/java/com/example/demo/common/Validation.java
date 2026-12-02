package com.example.demo.common;

import org.springframework.util.StringUtils;

import java.util.Arrays;

/**
 * 轻量入参校验：统一错误提示，避免非法枚举值或超长文本穿透到数据库。
 */
public final class Validation {

    private Validation() {
    }

    /**
     * 校验取值必须属于给定集合，否则抛出 BusinessException（由全局异常处理转成统一错误码）。
     */
    public static String requireOneOf(String field, String value, String... allowed) {
        if (!Arrays.asList(allowed).contains(value)) {
            throw new BusinessException(ErrorCode.VALUE_NOT_ALLOWED, field + " 取值不合法："
                    + (value == null ? "null" : value) + "，可选值：" + String.join("/", allowed));
        }
        return value;
    }

    public static String defaultIfBlank(String value, String fallback) {
        return StringUtils.hasText(value) ? value.trim() : fallback;
    }

    public static String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    public static void requireMaxLength(String field, String value, int max) {
        if (value != null && value.length() > max) {
            throw new BusinessException(ErrorCode.TEXT_TOO_LONG, field + " 长度不能超过 " + max + " 个字符");
        }
    }
}
