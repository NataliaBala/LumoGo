package pl.lumogo.backend.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

import java.util.Collection;

@Component
public class GoogleIdTokenVerifier {

    private static final String GOOGLE_JWK_SET_URI = "https://www.googleapis.com/oauth2/v3/certs";
    private static final String GOOGLE_ISSUER = "https://accounts.google.com";

    private final String clientId;
    private final JwtDecoder decoder;

    @Autowired
    public GoogleIdTokenVerifier(@Value("${app.google.client-id:}") String clientId) {
        this(clientId, NimbusJwtDecoder.withJwkSetUri(GOOGLE_JWK_SET_URI).build());
    }

    GoogleIdTokenVerifier(String clientId, JwtDecoder decoder) {
        this.clientId = clientId;
        this.decoder = decoder;
    }

    public VerifiedGoogleUser verify(String idToken) {
        if (clientId.isBlank()) {
            throw new GoogleAuthNotConfiguredException();
        }
        if (idToken == null || idToken.isBlank()) {
            throw new InvalidGoogleIdTokenException();
        }

        Jwt jwt;
        try {
            jwt = decoder.decode(idToken);
        } catch (JwtException | IllegalArgumentException ex) {
            throw new InvalidGoogleIdTokenException(ex);
        }

        String issuer = jwt.getIssuer() == null ? null : jwt.getIssuer().toString();
        if (!GOOGLE_ISSUER.equals(issuer) && !"accounts.google.com".equals(issuer)) {
            throw new InvalidGoogleIdTokenException();
        }
        if (!hasAudience(jwt.getAudience()) || !Boolean.TRUE.equals(jwt.getClaim("email_verified"))) {
            throw new InvalidGoogleIdTokenException();
        }

        String email = jwt.getClaimAsString("email");
        String subject = jwt.getSubject();
        int atIndex = email == null ? -1 : email.indexOf('@');
        if (atIndex <= 0 || atIndex == email.length() - 1 || subject == null || subject.isBlank()) {
            throw new InvalidGoogleIdTokenException();
        }

        return new VerifiedGoogleUser(
            email,
            nonBlank(jwt.getClaimAsString("given_name")),
            nonBlank(jwt.getClaimAsString("family_name")),
            subject
        );
    }

    private boolean hasAudience(Collection<String> audiences) {
        return audiences != null && audiences.contains(clientId);
    }

    private static String nonBlank(String value) {
        return value == null || value.isBlank() ? "" : value.trim();
    }

    public record VerifiedGoogleUser(String email, String firstName, String lastName, String subject) {
    }
}
