package com.project.ecommerce.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import com.project.ecommerce.dto.LoginRequest;
import com.project.ecommerce.dto.LoginResponse;
import com.project.ecommerce.dto.RegisterRequest;
import com.project.ecommerce.dto.UserResponse;
import com.project.ecommerce.entity.User;
import com.project.ecommerce.exception.DuplicateEmailException;
import com.project.ecommerce.exception.UnauthorizedException;
import com.project.ecommerce.repository.UserRepository;
import com.project.ecommerce.security.JwtUtil;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository repository;

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final JwtUtil jwtUtil = new JwtUtil("user-service-test-secret-user-service-1", 3_600_000L);

    private UserService service;

    @BeforeEach
    void setUp() {
        service = new UserService(repository, encoder, jwtUtil);
    }

    @Test
    void registerHashesPasswordNormalisesEmailAndForcesUserRole() {
        when(repository.existsByEmailIgnoreCase("alice@example.com")).thenReturn(false);
        when(repository.saveAndFlush(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(1L);
            return u;
        });

        UserResponse response = service.register(
                new RegisterRequest("  Alice  ", "  Alice@Example.COM ", "password123"));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(repository).saveAndFlush(saved.capture());

        assertEquals("alice@example.com", saved.getValue().getEmail());
        assertEquals("Alice", saved.getValue().getName());
        assertEquals("USER", saved.getValue().getRole());
        assertNotEquals("password123", saved.getValue().getPassword());
        assertTrue(encoder.matches("password123", saved.getValue().getPassword()));

        // The API response type has no password field at all.
        assertEquals(1L, response.id());
        assertEquals("alice@example.com", response.email());
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(repository.existsByEmailIgnoreCase("alice@example.com")).thenReturn(true);

        assertThrows(DuplicateEmailException.class, () ->
                service.register(new RegisterRequest("Alice", "alice@example.com", "password123")));

        verify(repository, never()).saveAndFlush(any(User.class));
    }

    @Test
    void registerTurnsDatabaseUniqueViolationIntoDuplicateEmail() {
        when(repository.existsByEmailIgnoreCase("alice@example.com")).thenReturn(false);
        when(repository.saveAndFlush(any(User.class))).thenThrow(new DataIntegrityViolationException("dup"));

        assertThrows(DuplicateEmailException.class, () ->
                service.register(new RegisterRequest("Alice", "alice@example.com", "password123")));
    }

    @Test
    void loginReturnsAValidTokenForCorrectCredentials() {
        User user = new User();
        user.setId(5L);
        user.setName("Bob");
        user.setEmail("bob@example.com");
        user.setRole("USER");
        user.setPassword(encoder.encode("password123"));
        when(repository.findByEmailIgnoreCase("bob@example.com")).thenReturn(Optional.of(user));

        LoginResponse response = service.login(new LoginRequest("Bob@Example.com", "password123"));

        assertTrue(jwtUtil.validateToken(response.token()));
        assertEquals("bob@example.com", jwtUtil.extractEmail(response.token()));
        assertEquals("USER", response.role());
    }

    private User bob() {
        User user = new User();
        user.setEmail("bob@example.com");
        user.setRole("USER");
        user.setPassword(encoder.encode("password123"));
        return user;
    }

    @Test
    void loginWithWrongPasswordIsRejectedWithAGenericMessage() {
        when(repository.findByEmailIgnoreCase("bob@example.com")).thenReturn(Optional.of(bob()));

        UnauthorizedException ex = assertThrows(UnauthorizedException.class, () ->
                service.login(new LoginRequest("bob@example.com", "WRONG-password")));

        assertEquals("Invalid email or password", ex.getMessage());
    }

    @Test
    void loginWithUnknownEmailGivesTheSameMessageSoAccountsCannotBeProbed() {
        when(repository.findByEmailIgnoreCase("ghost@example.com")).thenReturn(Optional.empty());

        UnauthorizedException ex = assertThrows(UnauthorizedException.class, () ->
                service.login(new LoginRequest("ghost@example.com", "password123")));

        assertEquals("Invalid email or password", ex.getMessage());
    }
}
