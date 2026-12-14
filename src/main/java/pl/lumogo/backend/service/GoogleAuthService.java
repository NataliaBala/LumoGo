package pl.lumogo.backend.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.lumogo.backend.dto.AuthResponse;
import pl.lumogo.backend.model.AppUser;
import pl.lumogo.backend.repository.AppUserRepository;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;

@Service
public class GoogleAuthService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final GoogleIdTokenVerifier idTokenVerifier;
    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;

    public GoogleAuthService(GoogleIdTokenVerifier idTokenVerifier, AppUserRepository users,
                             PasswordEncoder passwordEncoder, RefreshTokenService refreshTokenService) {
        this.idTokenVerifier = idTokenVerifier;
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.refreshTokenService = refreshTokenService;
    }

    @Transactional
    public AuthResponse signInOrRegister(String idToken) {
        GoogleIdTokenVerifier.VerifiedGoogleUser googleUser = idTokenVerifier.verify(idToken);
        String email = googleUser.email().trim().toLowerCase(Locale.ROOT);

        AppUser user = users.findByEmail(email).orElseGet(() -> createUser(googleUser, email));
        return refreshTokenService.issueForUser(user, "Logowanie przez Google pomyślne");
    }

    private AppUser createUser(GoogleIdTokenVerifier.VerifiedGoogleUser googleUser, String email) {
        String firstName = googleUser.firstName().isBlank()
            ? email.substring(0, email.indexOf('@'))
            : googleUser.firstName();
        AppUser user = new AppUser(firstName, googleUser.lastName(), email, passwordEncoder.encode(randomPassword()));
        return users.save(user);
    }

    private static String randomPassword() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
