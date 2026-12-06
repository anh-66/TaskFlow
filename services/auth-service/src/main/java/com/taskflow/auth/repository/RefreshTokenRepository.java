package com.taskflow.auth.repository;

import com.taskflow.auth.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Modifying;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select token from RefreshToken token join fetch token.user where token.tokenHash = :tokenHash")
    Optional<RefreshToken> findByTokenHashForUpdate(@Param("tokenHash") String tokenHash);

    @Query("select count(token) from RefreshToken token where token.user.id = :userId "
            + "and token.revokedAt is null and token.expiresAt > :now")
    long countActiveByUserId(@Param("userId") UUID userId, @Param("now") LocalDateTime now);

    @Modifying
    @Query("update RefreshToken token set token.revokedAt = :now where token.user.id = :userId "
            + "and token.revokedAt is null and token.expiresAt > :now")
    int revokeAllActiveByUserId(@Param("userId") UUID userId, @Param("now") LocalDateTime now);
}
