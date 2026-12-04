package tn.gestionstages.backend.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import tn.gestionstages.backend.entity.EmailOutbox;

public interface EmailOutboxRepository extends JpaRepository<EmailOutbox, Long> {

    @Query("SELECT e FROM EmailOutbox e WHERE e.status = :status ORDER BY e.createdAt ASC")
    List<EmailOutbox> findByStatusOrderByCreatedAtAsc(@Param("status") EmailOutbox.EmailStatus status);

    @Query("SELECT e FROM EmailOutbox e WHERE e.status = :status AND e.retryCount < :maxRetries ORDER BY e.createdAt ASC")
    List<EmailOutbox> findByStatusAndRetryCountLessThanOrderByCreatedAtAsc(
            @Param("status") EmailOutbox.EmailStatus status, @Param("maxRetries") int maxRetries);

    @Modifying
    @Transactional
    @Query(value = "UPDATE email_outbox SET status = :status, sent_at = :sentAt WHERE id = :id", nativeQuery = true)
    int markAsSent(@Param("id") Long id, @Param("status") String status, @Param("sentAt") LocalDateTime sentAt);

    @Modifying
    @Transactional
    @Query(value = "UPDATE email_outbox SET status = :status, error_message = :error, retry_count = retry_count + 1 WHERE id = :id", nativeQuery = true)
    int markAsFailed(@Param("id") Long id, @Param("status") String status, @Param("error") String error);
}