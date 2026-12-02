package com.example.demo.common;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 解析真实客户端 IP。
 * 只有直连地址属于可信代理（默认本机回环）时才读取 X-Forwarded-For / X-Real-IP，
 * 避免客户端伪造请求头绕过按 IP 的登录 / 注册限流；其他情况一律使用 RemoteAddr。
 */
@Component
public class ClientIpResolver {

    private static final int MAX_IP_LENGTH = 45;
    private static final String IP_PATTERN = "^[0-9A-Fa-f:.%]+$";

    private final Set<String> trustedProxies;

    public ClientIpResolver(@Value("${app.trusted-proxies:127.0.0.1,::1,0:0:0:0:0:0:0:1}") String trustedProxies) {
        this.trustedProxies = Arrays.stream(trustedProxies.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .collect(Collectors.toUnmodifiableSet());
    }

    public String resolve(HttpServletRequest request) {
        String remoteAddr = request.getRemoteAddr();
        if (!trustedProxies.contains(remoteAddr)) {
            return remoteAddr;
        }
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(forwardedFor)) {
            String first = forwardedFor.split(",")[0].trim();
            if (isValidIp(first)) {
                return first;
            }
        }
        String realIp = request.getHeader("X-Real-IP");
        if (StringUtils.hasText(realIp) && isValidIp(realIp.trim())) {
            return realIp.trim();
        }
        return remoteAddr;
    }

    private boolean isValidIp(String value) {
        return StringUtils.hasText(value)
                && value.length() <= MAX_IP_LENGTH
                && value.matches(IP_PATTERN);
    }
}
