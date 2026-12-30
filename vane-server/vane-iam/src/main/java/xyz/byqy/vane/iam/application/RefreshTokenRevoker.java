package xyz.byqy.vane.iam.application;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import xyz.byqy.vane.iam.domain.IamRefreshTokenRepository;

/**
 * 在独立事务中撤销刷新令牌族。
 * 检测到令牌重放后外层事务会抛 {@code AUTH_TOKEN_REUSED} 回滚，若共用事务撤销将被一起回滚。
 */
@Service
public class RefreshTokenRevoker {

    private final IamRefreshTokenRepository refreshTokens;

    public RefreshTokenRevoker(IamRefreshTokenRepository refreshTokens) {
        this.refreshTokens = refreshTokens;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void revokeFamily(UUID familyId, Instant now) {
        refreshTokens.revokeFamily(familyId, now);
    }
}
