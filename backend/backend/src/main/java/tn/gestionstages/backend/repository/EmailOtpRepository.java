package tn.gestionstages.backend.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import tn.gestionstages.backend.entity.EmailOtp;

public interface EmailOtpRepository extends JpaRepository<EmailOtp, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM EmailOtp e WHERE e.user.id = :userId")
    Optional<EmailOtp> findByUserIdWithLock(@Param("userId") Long userId);

    Optional<EmailOtp> findByUserId(Long userId);
}
