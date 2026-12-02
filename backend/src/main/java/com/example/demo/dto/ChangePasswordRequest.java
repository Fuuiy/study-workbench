package com.example.demo.dto;

/**
 * 登录用户修改自己的密码，需要先校验当前密码。
 */
public record ChangePasswordRequest(String currentPassword, String newPassword) {
}
