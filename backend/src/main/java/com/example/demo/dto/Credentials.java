package com.example.demo.dto;

/**
 * 注册 / 登录请求体：displayName 与 applyNote 仅注册时使用，均可为空。
 */
public record Credentials(String username, String password, String displayName, String applyNote) {
}
