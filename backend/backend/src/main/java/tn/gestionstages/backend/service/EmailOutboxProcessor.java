package tn.gestionstages.backend.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import tn.gestionstages.backend.entity.EmailOutbox;
import tn.gestionstages.backend.repository.EmailOutboxRepository;

@Service
public class EmailOutboxProcessor {
    private static final Logger log = LoggerFactory.getLogger(EmailOutboxProcessor.class);
    private static final int MAX_RETRIES = 3;

    private final EmailOutboxRepository outboxRepository;
    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final String fromAddress;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "email-outbox-processor");
        t.setDaemon(true);
        return t;
    });

    public EmailOutboxProcessor(EmailOutboxRepository outboxRepository,
                                ObjectProvider<JavaMailSender> mailSenderProvider,
                                @Value("${app.mail.from:no-reply@stagia.local}") String fromAddress) {
        this.outboxRepository = outboxRepository;
        this.mailSenderProvider = mailSenderProvider;
        this.fromAddress = fromAddress;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        log.info("Email outbox processor ready");
    }

    @Scheduled(fixedDelayString = "${app.email.outbox.poll-interval-ms:5000}")
    @Transactional
    public void processPending() {
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            log.debug("JavaMailSender not available, skipping email processing");
            return;
        }

        List<EmailOutbox> pending = outboxRepository.findByStatusAndRetryCountLessThanOrderByCreatedAtAsc(
                EmailOutbox.EmailStatus.PENDING, MAX_RETRIES);
        if (pending.isEmpty()) return;

        for (EmailOutbox email : pending) {
            try {
                sendEmail(mailSender, email);
                outboxRepository.markAsSent(email.getId(), EmailOutbox.EmailStatus.SENT.name(), LocalDateTime.now());
                log.debug("Email envoyé via outbox: id={}, to={}", email.getId(), email.getToEmail());
            } catch (MessagingException e) {
                String error = "Échec envoi email: " + e.getMessage();
                log.error("Outbox email failed: id={}, to={}, error={}", email.getId(), email.getToEmail(), error);
                outboxRepository.markAsFailed(email.getId(), EmailOutbox.EmailStatus.FAILED.name(), error);
            } catch (Exception e) {
                String error = "Erreur inattendue: " + e.getMessage();
                log.error("Outbox email error: id={}, to={}, error={}", email.getId(), email.getToEmail(), error);
                outboxRepository.markAsFailed(email.getId(), EmailOutbox.EmailStatus.FAILED.name(), error);
            }
        }
    }

    private void sendEmail(JavaMailSender mailSender, EmailOutbox email) throws MessagingException {
        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
        helper.setFrom(fromAddress);
        helper.setTo(email.getToEmail());
        helper.setSubject(email.getSubject());
        helper.setText(email.getBodyHtml(), true);
        mailSender.send(message);
    }

    public void shutdown() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}