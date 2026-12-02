package com.example.demo.dto;

/**
 * 暴露给前端的账号信息，不包含密码哈希；isAdmin 用于前端显示管理入口。
 */
public record UserDto(Long id, String username, String displayName, Boolean isAdmin) {
}
