package com.example.demo.common;

/**
 * 密码强度要求：8-64 位，且必须同时包含字母和数字。
 * 注册、登录后的改密、管理员重置密码、初始管理员创建统一使用这一套规则。
 */
public final class PasswordPolicy {

    private PasswordPolicy() {
    }

    public static void validate(String password) {
        String value = password == null ? "" : password.trim();
        if (value.length() < 8 || value.length() > 64) {
            throw new BusinessException(ErrorCode.PASSWORD_INVALID, "密码长度需为 8-64 位");
        }
        boolean hasLetter = false;
        boolean hasDigit = false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (Character.isLetter(c)) {
                hasLetter = true;
            } else if (Character.isDigit(c)) {
                hasDigit = true;
            }
        }
        if (!hasLetter || !hasDigit) {
            throw new BusinessException(ErrorCode.PASSWORD_INVALID, "密码需同时包含字母和数字");
        }
    }
}
