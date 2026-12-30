package xyz.byqy.vane.system.application;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

/**
 * 定时任务的分布式锁（Valkey）：带持有者令牌，Lua 原子校验并释放，防止超时后误删他机锁。
 */
final class JobLocks {

    private static final Logger log = LoggerFactory.getLogger(JobLocks.class);
    private static final Duration WARN_INTERVAL = Duration.ofMinutes(5);
    private static final Map<String, Instant> WARNED_AT = new ConcurrentHashMap<>();
    private static final DefaultRedisScript<Long> RELEASE_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
            Long.class);

    private JobLocks() {
    }

    /** 尝试加锁，成功返回本次持有的随机令牌。 */
    static Optional<String> tryAcquire(StringRedisTemplate redis, String key, Duration ttl) {
        String token = UUID.randomUUID().toString();
        try {
            boolean locked = Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key, token, ttl));
            return locked ? Optional.of(token) : Optional.empty();
        } catch (DataAccessException e) {
            warnUnavailable(key, e);
            return Optional.empty();
        }
    }

    /** 仅当锁仍归本持有者所有时释放锁；失败只告警，不影响任务结果。 */
    static void release(StringRedisTemplate redis, String key, String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        try {
            redis.execute(RELEASE_SCRIPT, List.of(key), token);
        } catch (DataAccessException e) {
            warnUnavailable(key, e);
        }
    }

    private static void warnUnavailable(String key, DataAccessException e) {
        Instant now = Instant.now();
        Instant last = WARNED_AT.get(key);
        if (last != null && last.plus(WARN_INTERVAL).isAfter(now)) {
            return;
        }
        WARNED_AT.put(key, now);
        log.warn("Valkey 不可用，跳过本轮任务（锁 {}）：{}", key, e.getMessage());
    }
}
