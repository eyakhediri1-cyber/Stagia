package tn.gestionstages.backend.service;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import jakarta.annotation.PostConstruct;
import tn.gestionstages.backend.dto.VerificationStatusResponse;
import tn.gestionstages.backend.entity.AppUser;
import tn.gestionstages.backend.entity.EmailOtp;
import tn.gestionstages.backend.entity.EmailOutbox;
import tn.gestionstages.backend.repository.EmailOtpRepository;
import tn.gestionstages.backend.repository.EmailOutboxRepository;
import tn.gestionstages.backend.repository.UserRepository;

@Service
public class EmailOtpService {
    private final EmailOtpRepository otpRepository;
    private final UserRepository userRepository;
    private final EmailOutboxRepository outboxRepository;
    private final OtpAttemptService attemptService;
    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${app.otp.secret}")
    private String otpSecret;

    public EmailOtpService(EmailOtpRepository otpRepository,
                           UserRepository userRepository,
                           EmailOutboxRepository outboxRepository,
                           OtpAttemptService attemptService) {
        this.otpRepository = otpRepository;
        this.userRepository = userRepository;
        this.outboxRepository = outboxRepository;
        this.attemptService = attemptService;
    }

    @PostConstruct
    public void validateOtpSecret() {
        if (otpSecret == null || otpSecret.isBlank()) {
            throw new IllegalStateException("app.otp.secret est obligatoire pour démarrer STAGIA");
        }
        byte[] secretBytes = otpSecret.getBytes(StandardCharsets.UTF_8);
        if (secretBytes.length < 32) {
            throw new IllegalStateException("app.otp.secret doit contenir au moins 32 octets");
        }

        String lower = otpSecret.toLowerCase();
        if (lower.contains("changeme") || lower.contains("change-this")
                || lower.matches("(.)\\1{31,}")) {
            throw new IllegalStateException("app.otp.secret est trop faible");
        }
    }

    @Transactional
    public void createAndSend(AppUser user) {
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Adresse email invalide.");
        }

        String otp = generateOtp();
        LocalDateTime now = LocalDateTime.now();

        EmailOtp existing = otpRepository.findByUserIdWithLock(user.getId()).orElse(null);
        String oldHash = existing == null ? null : existing.getCodeHash();
        LocalDateTime oldCreatedAt = existing == null ? null : existing.getCreatedAt();
        LocalDateTime oldExpiresAt = existing == null ? null : existing.getExpiresAt();
        LocalDateTime oldResendAt = existing == null ? null : existing.getResendAvailableAt();
        Integer oldAttempts = existing == null ? null : existing.getAttempts();
        Boolean oldUsed = existing == null ? null : existing.isUsed();

        EmailOtp record = existing == null ? new EmailOtp() : existing;
        record.setUser(user);
        record.setCodeHash(hash(otp));
        record.setCreatedAt(now);
        record.setExpiresAt(now.plusMinutes(5));
        record.setResendAvailableAt(now.plusSeconds(60));
        record.setAttempts(0);
        record.setUsed(false);

        otpRepository.saveAndFlush(record);

        // Store email in outbox for asynchronous sending after transaction commit
        String html = buildOtpEmailHtml(user.getFullName(), otp);
        EmailOutbox outbox = new EmailOutbox();
        outbox.setToEmail(user.getEmail());
        outbox.setSubject("Votre code de vérification STAGIA");
        outbox.setBodyHtml(html);
        outbox.setCreatedAt(now);
        outboxRepository.save(outbox);
    }

    @Transactional
    public void resend(String email) {
        String normalized = normalizeEmail(email);
        AppUser user = userRepository.findByEmail(normalized)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Compte introuvable."));
        if (user.isEmailVerified()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cette adresse email est déjà vérifiée.");
        }

        EmailOtp existing = otpRepository.findByUserIdWithLock(user.getId()).orElse(null);
        if (existing != null && existing.getResendAvailableAt().isAfter(LocalDateTime.now())) {
            long seconds = Math.max(0, Duration.between(LocalDateTime.now(), existing.getResendAvailableAt()).getSeconds());
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Veuillez patienter " + seconds + " secondes avant un nouveau renvoi.");
        }
        createAndSend(user);
    }

    public void verify(String email, String otp) {
        String normalized = normalizeEmail(email);
        if (otp == null || !otp.matches("\\d{6}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le code OTP doit contenir exactement 6 chiffres.");
        }

        OtpVerificationResult result = attemptService.processAttempt(normalized, hash(otp));
        switch (result.outcome()) {
            case VERIFIED -> { }
            case ACCOUNT_ALREADY_VERIFIED -> throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cette adresse email est déjà vérifiée.");
            case USED -> throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ce code OTP a déjà été utilisé.");
            case EXPIRED -> throw new ResponseStatusException(HttpStatus.GONE,
                    "Le code OTP a expiré. Demandez un nouveau code.");
            case NO_ACTIVE_CODE -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Aucun code OTP actif.");
            case BLOCKED -> throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Nombre maximal de tentatives atteint. Demandez un nouveau code.");
            case INCORRECT -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Code OTP incorrect. " + result.attemptsRemaining() + " tentative(s) restante(s).");
        }
    }

    @Transactional(readOnly = true)
    public VerificationStatusResponse status(String email) {
        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Adresse email obligatoire.");
        }
        String normalized = normalizeEmail(email);
        return userRepository.findByEmail(normalized).map(user -> {
            EmailOtp otp = otpRepository.findByUserId(user.getId()).orElse(null);
            long seconds = 0;
            if (!user.isEmailVerified() && otp != null) {
                seconds = Math.max(0, Duration.between(LocalDateTime.now(), otp.getResendAvailableAt()).getSeconds());
            }
            return new VerificationStatusResponse(true, user.isEmailVerified(), seconds);
        }).orElse(new VerificationStatusResponse(false, false, 0));
    }

    private String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Adresse email obligatoire.");
        }
        return email.trim().toLowerCase(java.util.Locale.ROOT);
    }

    private String generateOtp() {
        int value = secureRandom.nextInt(1_000_000);
        return String.format("%06d", value);
    }

    public String hash(String otp) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(otpSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal(otp.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte b : digest) hex.append(String.format("%02x", b));
            return hex.toString();
        } catch (Exception e) {
            throw new IllegalStateException("Impossible de protéger l'OTP", e);
        }
    }

    private String buildOtpEmailHtml(String fullName, String otp) {
        return """
            <html><body style="font-family:Arial,sans-serif;color:#1e293b;background:#f8fafc;padding:24px">
              <table role="presentation" style="max-width:560px;margin:auto;background:white;border-radius:16px;padding:32px;border:1px solid #e2e8f0">
                <tr><td>
                  <div style="font-size:24px;font-weight:800;color:#173b6c">STAGIA</div>
                  <h1 style="font-size:22px">Vérification de votre adresse email</h1>
                  <p>Bonjour %s, utilisez le code suivant pour activer votre compte STAGIA :</p>
                  <div style="font-size:34px;letter-spacing:10px;font-weight:800;color:#0f766e;text-align:center;padding:18px;background:#ecfdf5;border-radius:12px">%s</div>
                  <p><strong>Ce code expire dans 5 minutes.</strong></p>
                  <p style="color:#64748b;font-size:13px">Pour votre sécurité, ne partagez jamais ce code. STAGIA ne vous demandera jamais votre mot de passe ou votre OTP par téléphone.</p>
                </td></tr>
              </table>
            </body></html>
            """.formatted(fullName, otp);
    }
}
