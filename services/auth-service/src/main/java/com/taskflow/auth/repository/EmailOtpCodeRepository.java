package com.taskflow.auth.repository;

import com.taskflow.auth.entity.EmailOtpCode;
import com.taskflow.auth.entity.OtpPurpose;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

public interface EmailOtpCodeRepository extends JpaRepository<EmailOtpCode, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select o from EmailOtpCode o
            where lower(o.email) = lower(:email)
              and o.purpose = :purpose
              and o.consumedAt is null
            order by o.createdAt desc
            limit 1
            """)
    Optional<EmailOtpCode> findLatestActiveForUpdate(
            @Param("email") String email,
            @Param("purpose") OtpPurpose purpose);

    Optional<EmailOtpCode> findFirstByEmailIgnoreCaseAndPurposeOrderByCreatedAtDesc(
            String email,
            OtpPurpose purpose);

    @Modifying
    @Query("""
            update EmailOtpCode o
            set o.consumedAt = :now
            where lower(o.email) = lower(:email)
              and o.purpose = :purpose
              and o.consumedAt is null
            """)
    int consumeAllActive(
            @Param("email") String email,
            @Param("purpose") OtpPurpose purpose,
            @Param("now") LocalDateTime now);

    @Modifying
    @Query("delete from EmailOtpCode o where o.consumedAt is not null or o.expiresAt <= :now")
    int deleteConsumedOrExpired(@Param("now") LocalDateTime now);
}
