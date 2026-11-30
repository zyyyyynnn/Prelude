package com.prelude.llm.web;

import com.prelude.BusinessException;
import com.prelude.identity.api.CurrentAccount;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LlmRateLimitInterceptorTest {

    @Test
    void usesOneCapacityAndWindowSourceForRedisAndClientMessage() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        CurrentAccount account = mock(CurrentAccount.class);
        when(account.idOrNull()).thenReturn(7L);
        when(redis.execute(any(), anyList(), eq("10"), eq("10"), anyString(), eq("60"))).thenReturn(1L);
        LlmRateLimitInterceptor interceptor = new LlmRateLimitInterceptor(redis, account);

        assertThat(interceptor.preHandle(mock(HttpServletRequest.class), mock(HttpServletResponse.class), null)).isTrue();
        verify(redis).execute(any(), anyList(), eq("10"), eq("10"), anyString(), eq("60"));
    }

    @Test
    void messageDerivesTheWindowUnitFromConfiguration() {
        assertThat(LlmRateLimitInterceptor.rateLimitMessage(10, 60)).contains("10 次/分钟");
        assertThat(LlmRateLimitInterceptor.rateLimitMessage(10, 120)).contains("10 次/2 分钟");
        assertThat(LlmRateLimitInterceptor.rateLimitMessage(10, 30)).contains("10 次/30 秒");
    }

    @Test
    void rejectedRequestUsesTheSameLimitInTheMessage() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        CurrentAccount account = mock(CurrentAccount.class);
        when(account.idOrNull()).thenReturn(7L);
        when(redis.execute(any(), anyList(), any(), any(), any(), any())).thenReturn(0L);
        LlmRateLimitInterceptor interceptor = new LlmRateLimitInterceptor(redis, account);

        assertThatThrownBy(() -> interceptor.preHandle(
            mock(HttpServletRequest.class), mock(HttpServletResponse.class), null))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("10 次/分钟");
    }
}
