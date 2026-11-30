package com.prelude.llm.web;

import com.prelude.identity.api.CurrentAccount;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.lang.reflect.Field;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

@EnabledIfEnvironmentVariable(named = "PRELUDE_REDIS_SMOKE", matches = "true")
class LlmRateLimitInterceptorRedisTest {

    private static LettuceConnectionFactory factory;
    private static StringRedisTemplate redis;

    @BeforeAll
    static void connectRedis() {
        factory = new LettuceConnectionFactory(new RedisStandaloneConfiguration(
            System.getenv().getOrDefault("PRELUDE_REDIS_SMOKE_HOST", "127.0.0.1"),
            Integer.parseInt(System.getenv().getOrDefault("PRELUDE_REDIS_SMOKE_PORT", "16379"))));
        factory.afterPropertiesSet();
        redis = new StringRedisTemplate(factory);
    }

    @AfterAll
    static void closeRedis() {
        factory.destroy();
    }

    @Test
    void luaUsesTheSuppliedWindowInsteadOfAHardCodedMinute() throws Exception {
        LlmRateLimitInterceptor interceptor = new LlmRateLimitInterceptor(
            mock(StringRedisTemplate.class), mock(CurrentAccount.class));
        Field field = LlmRateLimitInterceptor.class.getDeclaredField("redisScript");
        field.setAccessible(true);
        @SuppressWarnings("unchecked")
        DefaultRedisScript<Long> script = (DefaultRedisScript<Long>) field.get(interceptor);
        String key = "rate-limit-test:" + UUID.randomUUID();

        assertThat(redis.execute(script, List.of(key), "1", "1", "1000", "120")).isOne();
        assertThat(redis.execute(script, List.of(key), "1", "1", "1060", "120")).isZero();
        redis.delete(key);
    }
}
