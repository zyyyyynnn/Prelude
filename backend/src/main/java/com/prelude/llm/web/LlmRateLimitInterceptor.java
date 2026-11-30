package com.prelude.llm.web;

import com.prelude.BusinessException;
import com.prelude.identity.api.CurrentAccount;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.Instant;
import java.util.Collections;

@Slf4j
@Component
@ConditionalOnProperty(prefix = "prelude.llm.rate-limit", name = "enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
public class LlmRateLimitInterceptor implements HandlerInterceptor {

    private static final int RATE_LIMIT_PER_MINUTE = 10;
    private static final int RATE_WINDOW_SECONDS = 60;

    private final StringRedisTemplate stringRedisTemplate;
    private final CurrentAccount currentAccount;

    private static final String LUA_LIMIT_SCRIPT =
        "local key = KEYS[1]\n" +
        "local capacity = tonumber(ARGV[1])\n" +
        "local rate = tonumber(ARGV[2])\n" +
        "local now = tonumber(ARGV[3])\n" +
        "local interval = tonumber(ARGV[4])\n" +
        "local state = redis.call('HMGET', key, 'tokens', 'last_update')\n" +
        "local tokens = tonumber(state[1])\n" +
        "local last_update = tonumber(state[2])\n" +
        "if not tokens then\n" +
        "    tokens = capacity\n" +
        "    last_update = now\n" +
        "else\n" +
        "    local elapsed = now - last_update\n" +
        "    if elapsed > 0 then\n" +
        "        tokens = math.min(capacity, tokens + elapsed * (rate / interval))\n" +
        "        last_update = now\n" +
        "    end\n" +
        "end\n" +
        "if tokens >= 1 then\n" +
        "    tokens = tokens - 1\n" +
        "    redis.call('HMSET', key, 'tokens', tokens, 'last_update', last_update)\n" +
        "    redis.call('EXPIRE', key, interval * 2)\n" +
        "    return 1\n" +
        "else\n" +
        "    redis.call('HMSET', key, 'tokens', tokens, 'last_update', last_update)\n" +
        "    redis.call('EXPIRE', key, interval * 2)\n" +
        "    return 0\n" +
        "end";

    private final DefaultRedisScript<Long> redisScript = new DefaultRedisScript<>(LUA_LIMIT_SCRIPT, Long.class);

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        Long accountId = currentAccount.idOrNull();
        if (accountId == null) {
            return true;
        }

        String key = "ratelimit:account:" + accountId;
        long now = Instant.now().getEpochSecond();
        Long result = stringRedisTemplate.execute(
            redisScript,
            Collections.singletonList(key),
            String.valueOf(RATE_LIMIT_PER_MINUTE),
            String.valueOf(RATE_LIMIT_PER_MINUTE),
            String.valueOf(now),
            String.valueOf(RATE_WINDOW_SECONDS)
        );

        if (result != null && result == 0) {
            log.warn("Account {} exceeded rate limit for LLM calls", accountId);
            throw BusinessException.rateLimited(rateLimitMessage(RATE_LIMIT_PER_MINUTE, RATE_WINDOW_SECONDS));
        }

        return true;
    }

    static String rateLimitMessage(int limit, int windowSeconds) {
        String window = windowSeconds == 60
            ? "分钟"
            : windowSeconds % 60 == 0
                ? (windowSeconds / 60) + " 分钟"
                : windowSeconds + " 秒";
        return "请求过于频繁，大模型接口限额 " + limit + " 次/" + window + "，请稍后再试";
    }
}
