package xyz.byqy.vane.iam.domain;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface IamRefreshTokenRepository extends JpaRepository<IamRefreshToken, UUID> {

    Optional<IamRefreshToken> findByTokenHash(String tokenHash);

    /** 刷新轮换时加悲观写锁，防止并发刷新竞态绕过一次性校验。 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from IamRefreshToken t where t.tokenHash = :tokenHash")
    Optional<IamRefreshToken> findForUpdateByTokenHash(@Param("tokenHash") String tokenHash);

    /** 个人中心的会话设备列表：一次性取回本人所有未撤销令牌，按族聚合出活跃会话。 */
    List<IamRefreshToken> findByUserIdAndRevokedAtIsNull(UUID userId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update IamRefreshToken t set t.revokedAt = :now where t.familyId = :familyId and t.revokedAt is null")
    int revokeFamily(@Param("familyId") UUID familyId, @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update IamRefreshToken t set t.revokedAt = :now where t.userId = :userId and t.revokedAt is null")
    int revokeAllByUserId(@Param("userId") UUID userId, @Param("now") Instant now);
}
