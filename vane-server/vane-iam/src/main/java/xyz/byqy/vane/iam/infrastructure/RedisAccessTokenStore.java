package xyz.byqy.vane.iam.infrastructure;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import xyz.byqy.vane.iam.application.AccessTokenStore;

/** Valkey/Redis 实现：以哈希为键，TTL 与 access 有效期一致。 */
@Component
@ConditionalOnProperty(prefix = "vane.auth", name = "token-store", havingValue = "redis", matchIfMissing = true)
public class RedisAccessTokenStore implements AccessTokenStore {

    private static final String PREFIX = "vane:at:";
    private static final String CUTOFF_PREFIX = "vane:at:cutoff:";
    private static final Duration CUTOFF_TTL = Duration.ofHours(2);

    private final StringRedisTemplate redis;

    public RedisAccessTokenStore(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public void store(String tokenHash, UUID userId, Duration ttl) {
        redis.opsForValue().set(PREFIX + tokenHash, userId + ":" + System.currentTimeMillis(), ttl);
    }

    @Override
    public Optional<UUID> resolve(String tokenHash) {
        String value = redis.opsForValue().get(PREFIX + tokenHash);
        if (value == null) {
            return Optional.empty();
        }
        int sep = value.indexOf(':');
        if (sep < 0) {
            // 兼容旧格式（仅 UUID）
            return Optional.of(UUID.fromString(value));
        }
        UUID userId = UUID.fromString(value.substring(0, sep));
        long issuedAt = Long.parseLong(value.substring(sep + 1));
        String cutoff = redis.opsForValue().get(CUTOFF_PREFIX + userId);
        if (cutoff != null && issuedAt < Long.parseLong(cutoff)) {
            redis.delete(PREFIX + tokenHash);
            return Optional.empty();
        }
        return Optional.of(userId);
    }

    @Override
    public void revoke(String tokenHash) {
        redis.delete(PREFIX + tokenHash);
    }

    @Override
    public void revokeAllForUser(UUID userId) {
        // 截止时间大于此刻，确保同一毫秒内已签发的旧令牌失效
        redis.opsForValue().set(CUTOFF_PREFIX + userId, String.valueOf(System.currentTimeMillis() + 1), CUTOFF_TTL);
    }
}
