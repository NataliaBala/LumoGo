package pl.lumogo.backend.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.lumogo.backend.dto.AuthResponse;
import pl.lumogo.backend.model.AppUser;
import pl.lumogo.backend.model.RefreshToken;
import pl.lumogo.backend.repository.AppUserRepository;
import pl.lumogo.backend.repository.RefreshTokenRepository;
import pl.lumogo.backend.security.TokenService;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

@Service
public class RefreshTokenService {

    private static final Duration DEFAULT_REFRESH_TTL = Duration.ofDays(90);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final RefreshTokenRepository refreshTokenRepository;
    private final AppUserRepository appUserRepository;
    private final TokenService tokenService;
    private final Duration refreshTtl;
    private final Clock clock;

    @Autowired
    public RefreshTokenService(
        RefreshTokenRepository refreshTokenRepository,
        AppUserRepository appUserRepository,
        TokenService tokenService,
        @Value("${app.jwt.refresh-ttl-days:90}") long refreshTtlDays
    ) {
        this(refreshTokenRepository, appUserRepository, tokenService, Duration.ofDays(refreshTtlDays), Clock.systemUTC());
    }

    RefreshTokenService(
        RefreshTokenRepository refreshTokenRepository,
        AppUserRepository appUserRepository,
        TokenService tokenService,
        Duration refreshTtl,
        Clock clock
    ) {
        if (refreshTtl.isNegative() || refreshTtl.isZero()) {
            throw new IllegalArgumentException("Refresh token lifetime must be positive");
        }
        this.refreshTokenRepository = refreshTokenRepository;
        this.appUserRepository = appUserRepository;
        this.tokenService = tokenService;
        this.refreshTtl = refreshTtl;
        this.clock = clock;
    }

    @Transactional
    public AuthResponse issueForUser(AppUser user, String message) {
        String refreshToken = createToken();
        refreshTokenRepository.save(new RefreshToken(hash(refreshToken), user.getEmail(), clock.instant().plus(refreshTtl)));
        return AuthResponse.of(user, message)
            .withTokens(tokenService.issue(user.getEmail()), refreshToken, tokenService.getTtlSeconds());
    }

    @Transactional
    public AuthResponse refresh(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new IllegalArgumentException("Refresh token jest wymagany");
        }

        String tokenHash = hash(rawToken);
        RefreshToken current = refreshTokenRepository.findValidForUpdate(tokenHash, clock.instant())
            .orElseThrow(() -> new IllegalArgumentException("Refresh token jest nieprawidłowy lub wygasł"));
        AppUser user = appUserRepository.findByEmail(current.getUserEmail())
            .orElseThrow(() -> new IllegalArgumentException("Refresh token jest nieprawidłowy lub wygasł"));

        refreshTokenRepository.delete(current);
        return issueForUser(user, "Token odświeżony pomyślnie");
    }

    @Transactional
    public void revokeAll(String email) {
        refreshTokenRepository.deleteByUserEmail(email);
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
