package com.example.demo.dto;

/**
 * 管理员审核注册申请：approved=true 通过，false 拒绝；reason 为拒绝理由，选填。
 */
public record ReviewRequest(Boolean approved, String reason) {
}
