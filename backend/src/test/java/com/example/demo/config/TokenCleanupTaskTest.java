package com.example.demo.config;

import com.example.demo.mapper.AuthTokenMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 过期 Token 清理任务：按过期时间删除历史令牌。
 */
@ExtendWith(MockitoExtension.class)
class TokenCleanupTaskTest {

    @Mock
    private AuthTokenMapper tokenMapper;

    @Test
    @DisplayName("清理任务删除过期 Token")
    void cleanupDeletesExpiredTokens() {
        when(tokenMapper.delete(any())).thenReturn(3);

        new TokenCleanupTask(tokenMapper).cleanupExpiredTokens();

        verify(tokenMapper).delete(any());
    }
}
