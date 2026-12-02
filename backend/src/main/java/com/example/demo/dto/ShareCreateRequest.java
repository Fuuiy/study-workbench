package com.example.demo.dto;

/**
 * 创建分享：type=SKILL 需要 planId，type=RECORD 需要 taskId，type=MONTH 需要 month（yyyy-MM）。
 */
public record ShareCreateRequest(String type, Long planId, Long taskId, String month) {
}
