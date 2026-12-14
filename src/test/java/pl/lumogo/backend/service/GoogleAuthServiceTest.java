package pl.lumogo.backend.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import pl.lumogo.backend.model.AppUser;
import pl.lumogo.backend.repository.AppUserRepository;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GoogleAuthServiceTest {

    @Mock
    private GoogleIdTokenVerifier idTokenVerifier;
    @Mock
    private AppUserRepository users;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private RefreshTokenService refreshTokenService;

    @Test
    void createsAccountWithVerifiedIdentityWhenEmailIsNew() {
        GoogleAuthService service = new GoogleAuthService(idTokenVerifier, users, passwordEncoder, refreshTokenService);
        when(idTokenVerifier.verify("id-token")).thenReturn(
            new GoogleIdTokenVerifier.VerifiedGoogleUser("New.User@Example.com", "New", "User", "subject"));
        when(users.findByEmail("new.user@example.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode(anyString())).thenReturn("random-password-hash");
        when(users.save(any(AppUser.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.signInOrRegister("id-token");

        ArgumentCaptor<AppUser> savedUser = ArgumentCaptor.forClass(AppUser.class);
        verify(users).save(savedUser.capture());
        assertEquals("new.user@example.com", savedUser.getValue().getEmail());
        assertEquals("New", savedUser.getValue().getFirstName());
        assertEquals("User", savedUser.getValue().getLastName());
        assertEquals("random-password-hash", savedUser.getValue().getPassword());
        verify(refreshTokenService).issueForUser(savedUser.getValue(), "Logowanie przez Google pomyślne");
    }

    @Test
    void signsIntoExistingAccountWithoutCreatingDuplicate() {
        GoogleAuthService service = new GoogleAuthService(idTokenVerifier, users, passwordEncoder, refreshTokenService);
        AppUser existingUser = new AppUser("Saved", "Name", "user@example.com", "existing-password-hash");
        when(idTokenVerifier.verify("id-token")).thenReturn(
            new GoogleIdTokenVerifier.VerifiedGoogleUser("USER@example.com", "Google", "Name", "subject"));
        when(users.findByEmail("user@example.com")).thenReturn(Optional.of(existingUser));

        service.signInOrRegister("id-token");

        verify(users, never()).save(any(AppUser.class));
        verify(passwordEncoder, never()).encode(anyString());
        verify(refreshTokenService).issueForUser(existingUser, "Logowanie przez Google pomyślne");
    }
}
