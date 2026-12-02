package com.example.demo.service;

import com.example.demo.common.RateLimitException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 登录 / 注册的轻量限流与失败锁定（进程内存储，重启后清零）。
 * <ul>
 *   <li>登录：同一 IP 5 分钟内最多 10 次尝试</li>
 *   <li>登录：同一用户名连续失败 5 次锁定 15 分钟</li>
 *   <li>注册：同一 IP 1 小时内最多 5 次尝试</li>
 * </ul>
 * 超限统一抛出 {@link RateLimitException}，由全局异常处理返回 HTTP 429。
 */
@Service
public class AuthAttemptService {

    static final int LOGIN_IP_LIMIT = 10;
    static final Duration LOGIN_IP_WINDOW = Duration.ofMinutes(5);
    static final int REGISTER_IP_LIMIT = 5;
    static final Duration REGISTER_IP_WINDOW = Duration.ofHours(1);
    static final int LOGIN_FAILURE_LIMIT = 5;
    static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    private final Clock clock;
    private final Map<String, Deque<Instant>> loginAttemptsByIp = new ConcurrentHashMap<>();
    private final Map<String, Deque<Instant>> registerAttemptsByIp = new ConcurrentHashMap<>();
    private final Map<String, FailureRecord> loginFailuresByUser = new ConcurrentHashMap<>();

    public AuthAttemptService() {
        this(Clock.systemDefaultZone());
    }

    AuthAttemptService(Clock clock) {
        this.clock = clock;
    }

    /**
     * 登录前检查：先看用户名是否处于锁定期，再累计并检查 IP 频率。
     */
    public synchronized void checkLoginAllowed(String ip, String username) {
        String key = usernameKey(username);
        FailureRecord failure = loginFailuresByUser.get(key);
        Instant now = clock.instant();
        if (failure != null && failure.lockedUntil != null && now.isBefore(failure.lockedUntil)) {
            throw new RateLimitException("登录尝试过于频繁，请 15 分钟后再试");
        }
        recordAttempt(loginAttemptsByIp, ipKey(ip), now, LOGIN_IP_WINDOW, LOGIN_IP_LIMIT,
                "登录尝试过于频繁，请稍后再试");
    }

    /**
     * 注册前检查 IP 频率。每次调用都计入一次注册尝试。
     */
    public synchronized void checkRegisterAllowed(String ip) {
        recordAttempt(registerAttemptsByIp, ipKey(ip), clock.instant(), REGISTER_IP_WINDOW, REGISTER_IP_LIMIT,
                "注册尝试过于频繁，请稍后再试");
    }

    public synchronized void recordLoginFailure(String username) {
        String key = usernameKey(username);
        Instant now = clock.instant();
        FailureRecord record = loginFailuresByUser.computeIfAbsent(key, k -> new FailureRecord());
        if (record.lockedUntil != null && now.isAfter(record.lockedUntil)) {
            record.failures = 0;
            record.lockedUntil = null;
        }
        record.failures++;
        if (record.failures >= LOGIN_FAILURE_LIMIT) {
            record.failures = 0;
            record.lockedUntil = now.plus(LOCK_DURATION);
        }
    }

    public synchronized void clearLoginFailures(String username) {
        loginFailuresByUser.remove(usernameKey(username));
    }

    private void recordAttempt(Map<String, Deque<Instant>> store, String key, Instant now,
                               Duration window, int limit, String message) {
        Deque<Instant> attempts = store.computeIfAbsent(key, k -> new ArrayDeque<>());
        Instant threshold = now.minus(window);
        while (!attempts.isEmpty() && attempts.peekFirst().isBefore(threshold)) {
            attempts.pollFirst();
        }
        if (attempts.size() >= limit) {
            throw new RateLimitException(message);
        }
        attempts.addLast(now);
    }

    private String ipKey(String ip) {
        return ip == null || ip.isBlank() ? "unknown" : ip.trim();
    }

    private String usernameKey(String username) {
        String value = username == null ? "" : username.trim();
        return value.isEmpty() ? "<blank>" : value;
    }

    private static final class FailureRecord {
        private int failures;
        private Instant lockedUntil;
    }
}
