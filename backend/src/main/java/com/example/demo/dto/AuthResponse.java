package com.example.demo.dto;

/**
 * 注册 / 登录成功后的返回：token 由前端保存，user 用于展示当前账号。
 */
public record AuthResponse(String token, UserDto user) {
}
