package com.example.demo.common;

/**
 * 注册审核状态：新注册账号为 PENDING，管理员通过后为 APPROVED，拒绝为 REJECTED。
 * 已有账号与引导管理员在升级时默认为 APPROVED，不会被锁在门外。
 */
public final class ReviewStatus {

    public static final String PENDING = "PENDING";
    public static final String APPROVED = "APPROVED";
    public static final String REJECTED = "REJECTED";

    private ReviewStatus() {
    }
}
