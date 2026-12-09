package com.taskflow.auth.repository;

import com.taskflow.auth.entity.GoogleLoginCode;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Modifying;

import java.util.Optional;
import java.util.UUID;

public interface GoogleLoginCodeRepository extends JpaRepository<GoogleLoginCode, UUID> {
    @Modifying
    @Query("delete from GoogleLoginCode code where code.consumedAt is not null or code.expiresAt <= :now")
    int deleteConsumedOrExpired(@Param("now") java.time.LocalDateTime now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select code from GoogleLoginCode code join fetch code.user where code.codeHash = :codeHash")
    Optional<GoogleLoginCode> findByCodeHashForUpdate(@Param("codeHash") String codeHash);
}
