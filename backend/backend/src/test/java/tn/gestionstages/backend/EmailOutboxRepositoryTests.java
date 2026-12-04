package tn.gestionstages.backend;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;

import tn.gestionstages.backend.entity.EmailOutbox;
import tn.gestionstages.backend.repository.EmailOutboxRepository;

@DataJpaTest
@TestPropertySource(locations = "classpath:application.properties")
class EmailOutboxRepositoryTests {

    @Autowired
    private EmailOutboxRepository outboxRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void saveAndFindPending() {
        EmailOutbox email = new EmailOutbox();
        email.setToEmail("test@example.com");
        email.setSubject("Test");
        email.setBodyHtml("<html>test</html>");
        email.setCreatedAt(LocalDateTime.now());

        EmailOutbox saved = outboxRepository.save(email);
        assertNotNull(saved.getId());

        List<EmailOutbox> pending = outboxRepository.findByStatusOrderByCreatedAtAsc(EmailOutbox.EmailStatus.PENDING);
        assertEquals(1, pending.size());
        assertEquals("test@example.com", pending.get(0).getToEmail());
    }

    @Test
    void findByStatusAndRetryCountLessThan() {
        EmailOutbox email = new EmailOutbox();
        email.setToEmail("test@example.com");
        email.setSubject("Test");
        email.setBodyHtml("<html>test</html>");
        email.setCreatedAt(LocalDateTime.now());
        email.setRetryCount(0);
        outboxRepository.save(email);

        EmailOutbox email2 = new EmailOutbox();
        email2.setToEmail("test2@example.com");
        email2.setSubject("Test2");
        email2.setBodyHtml("<html>test2</html>");
        email2.setCreatedAt(LocalDateTime.now());
        email2.setRetryCount(3);
        outboxRepository.save(email2);

        List<EmailOutbox> results = outboxRepository.findByStatusAndRetryCountLessThanOrderByCreatedAtAsc(
                EmailOutbox.EmailStatus.PENDING, 2);
        assertEquals(1, results.size());
        assertEquals("test@example.com", results.get(0).getToEmail());
    }

    @Test
    @Transactional
    void markAsSent() {
        EmailOutbox email = new EmailOutbox();
        email.setToEmail("test@example.com");
        email.setSubject("Test");
        email.setBodyHtml("<html>test</html>");
        email.setCreatedAt(LocalDateTime.now());
        EmailOutbox saved = outboxRepository.save(email);
        entityManager.flush();
        entityManager.clear();

        outboxRepository.markAsSent(saved.getId(), EmailOutbox.EmailStatus.SENT.name(), LocalDateTime.now());
        entityManager.flush();
        entityManager.clear();

        Optional<EmailOutbox> found = outboxRepository.findById(saved.getId());
        assertTrue(found.isPresent());
        assertEquals(EmailOutbox.EmailStatus.SENT, found.get().getStatus());
        assertNotNull(found.get().getSentAt());
    }

    @Test
    @Transactional
    void markAsFailed() {
        EmailOutbox email = new EmailOutbox();
        email.setToEmail("test@example.com");
        email.setSubject("Test");
        email.setBodyHtml("<html>test</html>");
        email.setCreatedAt(LocalDateTime.now());
        EmailOutbox saved = outboxRepository.save(email);
        entityManager.flush();
        entityManager.clear();

        outboxRepository.markAsFailed(saved.getId(), EmailOutbox.EmailStatus.FAILED.name(), "SMTP error");
        entityManager.flush();
        entityManager.clear();

        Optional<EmailOutbox> found = outboxRepository.findById(saved.getId());
        assertTrue(found.isPresent());
        assertEquals(EmailOutbox.EmailStatus.FAILED, found.get().getStatus());
        assertEquals("SMTP error", found.get().getErrorMessage());
        assertEquals(1, found.get().getRetryCount());
    }
}