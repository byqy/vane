package xyz.byqy.vane.iam.application;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

/** access 令牌的服务端状态（03 §14）：只存哈希，可即时撤销。 */
public interface AccessTokenStore {

    void store(String tokenHash, UUID userId, Duration ttl);

    Optional<UUID> resolve(String tokenHash);

    void revoke(String tokenHash);

    /** 立即使指定用户在此刻之前签发的所有 access 令牌失效。 */
    default void revokeAllForUser(UUID userId) {
        // 兼容测试替身默认空实现；正式实现见 Redis/InMemoryAccessTokenStore
    }
}
