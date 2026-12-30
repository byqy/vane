package xyz.byqy.vane.iam.application;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

/** 登录第二步的一次性挑战令牌（03 §14：mfaToken，5 分钟、校验成功或锁定时销毁）。 */
public interface MfaChallengeStore {

    void store(String tokenHash, UUID userId, Duration ttl);

    /** 只读查询，不销毁令牌（用于先校验验证码，避免输错一次即作废）。 */
    default Optional<UUID> peek(String tokenHash) {
        return consume(tokenHash);
    }

    /** 取出即删除，保证一次性。 */
    Optional<UUID> consume(String tokenHash);
}
