package com.cts.springboot.repository;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.cts.springboot.model.PasswordResetToken;

@Repository
public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {

    Optional<PasswordResetToken> findByToken(String token);

    /** Requests made for an email since a cut-off — used for hourly rate limiting. */
    long countByEmailAndCreatedAtAfter(String email, Instant cutoff);
}
