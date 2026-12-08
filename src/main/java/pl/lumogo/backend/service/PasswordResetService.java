package pl.lumogo.backend.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;
import pl.lumogo.backend.model.AppUser;
import pl.lumogo.backend.model.PasswordResetToken;
import pl.lumogo.backend.repository.AppUserRepository;
import pl.lumogo.backend.repository.PasswordResetTokenRepository;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;

@Service
public class PasswordResetService {

    private static final Logger LOGGER = LoggerFactory.getLogger(PasswordResetService.class);
    private static final Duration TOKEN_LIFETIME = Duration.ofMinutes(30);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AppUserRepository appUserRepository;
    private final PasswordResetTokenRepository resetTokenRepository;
    private final RefreshTokenService refreshTokenService;
    private final PasswordEncoder passwordEncoder;
    private final JavaMailSender mailSender;
    private final String resetUrl;
    private final String fromAddress;
    private final Clock clock;

    @Autowired
    public PasswordResetService(
        AppUserRepository appUserRepository,
        PasswordResetTokenRepository resetTokenRepository,
        RefreshTokenService refreshTokenService,
        PasswordEncoder passwordEncoder,
        JavaMailSender mailSender,
        @Value("${app.password-reset.url:lumogo://reset-password}") String resetUrl,
        @Value("${app.mail.from:no-reply@lumogo.app}") String fromAddress
    ) {
        this(appUserRepository, resetTokenRepository, refreshTokenService, passwordEncoder, mailSender, resetUrl, fromAddress, Clock.systemUTC());
    }

    PasswordResetService(
        AppUserRepository appUserRepository,
        PasswordResetTokenRepository resetTokenRepository,
        RefreshTokenService refreshTokenService,
        PasswordEncoder passwordEncoder,
        JavaMailSender mailSender,
        String resetUrl,
        String fromAddress,
        Clock clock
    ) {
        this.appUserRepository = appUserRepository;
        this.resetTokenRepository = resetTokenRepository;
        this.refreshTokenService = refreshTokenService;
        this.passwordEncoder = passwordEncoder;
        this.mailSender = mailSender;
        this.resetUrl = resetUrl;
        this.fromAddress = fromAddress;
        this.clock = clock;
    }

    @Transactional
    public void requestReset(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("E-mail jest wymagany");
        }

        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        AppUser user = appUserRepository.findByEmail(normalizedEmail).orElse(null);
        if (user == null) {
            return;
        }

        resetTokenRepository.deleteByEmail(normalizedEmail);
        String token = createToken();
        resetTokenRepository.save(new PasswordResetToken(hash(token), normalizedEmail, clock.instant().plus(TOKEN_LIFETIME)));

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(normalizedEmail);
        message.setSubject("Reset your LumoGo password");
        message.setText("Use this link within 30 minutes to reset your password:\n\n"
            + UriComponentsBuilder.fromUriString(resetUrl).queryParam("token", token).build().encode().toUriString()
            + "\n\nIf you did not request this, you can ignore this email.");
        try {
            mailSender.send(message);
        } catch (MailException ex) {
            resetTokenRepository.deleteByEmail(normalizedEmail);
            LOGGER.error("Unable to send password reset email", ex);
        }
    }

    @Transactional
    public void resetPassword(String token, String newPassword) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("Token resetujący jest wymagany");
        }
        AuthService.validatePassword(newPassword);

        PasswordResetToken resetToken = resetTokenRepository.findByTokenHash(hash(token))
            .filter(saved -> saved.getExpiresAt().isAfter(clock.instant()))
            .orElseThrow(() -> new IllegalArgumentException("Token resetujący jest nieprawidłowy lub wygasł"));

        AppUser user = appUserRepository.findByEmail(resetToken.getEmail())
            .orElseThrow(() -> new IllegalArgumentException("Token resetujący jest nieprawidłowy lub wygasł"));
        user.setPassword(passwordEncoder.encode(newPassword));
        appUserRepository.save(user);
        refreshTokenService.revokeAll(user.getEmail());
        resetTokenRepository.deleteByEmail(resetToken.getEmail());
    }

    private static String createToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }
}
