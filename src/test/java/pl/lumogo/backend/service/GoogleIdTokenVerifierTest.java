package pl.lumogo.backend.service;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GoogleIdTokenVerifierTest {

    private final JwtDecoder decoder = mock(JwtDecoder.class);
    private final GoogleIdTokenVerifier verifier = new GoogleIdTokenVerifier("lumogo-client", decoder);

    @Test
    void acceptsVerifiedTokenForConfiguredClient() {
        when(decoder.decode("valid-token")).thenReturn(googleJwt(
            "https://accounts.google.com", List.of("lumogo-client"), true));

        GoogleIdTokenVerifier.VerifiedGoogleUser user = verifier.verify("valid-token");

        assertEquals("natalia@example.com", user.email());
        assertEquals("Natalia", user.firstName());
        assertEquals("Bala", user.lastName());
        assertEquals("google-subject", user.subject());
    }

    @Test
    void rejectsWrongAudienceOrUnverifiedEmail() {
        when(decoder.decode("wrong-audience")).thenReturn(googleJwt(
            "https://accounts.google.com", List.of("other-client"), true));
        when(decoder.decode("unverified")).thenReturn(googleJwt(
            "https://accounts.google.com", List.of("lumogo-client"), false));

        assertThrows(InvalidGoogleIdTokenException.class, () -> verifier.verify("wrong-audience"));
        assertThrows(InvalidGoogleIdTokenException.class, () -> verifier.verify("unverified"));
        assertThrows(InvalidGoogleIdTokenException.class, () -> verifier.verify(" "));
    }

    @Test
    void rejectsWrongIssuerAndInvalidSignature() {
        when(decoder.decode("wrong-issuer")).thenReturn(googleJwt(
            "https://attacker.example", List.of("lumogo-client"), true));
        when(decoder.decode("bad-signature")).thenThrow(new JwtException("invalid signature"));

        assertThrows(InvalidGoogleIdTokenException.class, () -> verifier.verify("wrong-issuer"));
        assertThrows(InvalidGoogleIdTokenException.class, () -> verifier.verify("bad-signature"));
    }

    private static Jwt googleJwt(String issuer, List<String> audience, boolean verifiedEmail) {
        return Jwt.withTokenValue("test-token")
            .header("alg", "RS256")
            .issuer(issuer)
            .subject("google-subject")
            .audience(audience)
            .claim("email", "natalia@example.com")
            .claim("email_verified", verifiedEmail)
            .claim("given_name", "Natalia")
            .claim("family_name", "Bala")
            .build();
    }
}
