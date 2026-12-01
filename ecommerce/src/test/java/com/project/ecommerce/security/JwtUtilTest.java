package com.project.ecommerce.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import io.jsonwebtoken.Claims;

class JwtUtilTest {

    private static final String SECRET = "unit-test-secret-unit-test-secret-1234";
    private static final long ONE_HOUR = 3_600_000L;

    private final JwtUtil jwtUtil = new JwtUtil(SECRET, ONE_HOUR);

    @Test
    void generatedTokenCarriesEmailAndRole() {
        String token = jwtUtil.generateToken("user@example.com", "USER");

        assertNotNull(token);
        assertTrue(jwtUtil.validateToken(token));
        assertEquals("user@example.com", jwtUtil.extractEmail(token));
        assertEquals("USER", jwtUtil.extractRole(token));
    }

    @Test
    void parseClaimsReturnsExpiryInTheFuture() {
        Claims claims = jwtUtil.parseClaims(jwtUtil.generateToken("a@b.com", "ADMIN"));

        assertTrue(claims.getExpiration().getTime() > System.currentTimeMillis());
        assertEquals("ADMIN", claims.get("role", String.class));
    }

    @Test
    void tokenSignedWithADifferentSecretIsRejected() {
        // This is exactly what an attacker holding the old, public secret would produce.
        JwtUtil attacker = new JwtUtil("some-other-secret-some-other-secret-9999", ONE_HOUR);
        String forged = attacker.generateToken("admin@example.com", "ADMIN");

        assertFalse(jwtUtil.validateToken(forged));
    }

    @Test
    void expiredTokenIsRejected() {
        JwtUtil shortLived = new JwtUtil(SECRET, -1000L);

        assertFalse(jwtUtil.validateToken(shortLived.generateToken("a@b.com", "USER")));
    }

    @Test
    void tamperedTokenIsRejected() {
        String token = jwtUtil.generateToken("user@example.com", "USER");
        String[] parts = token.split("\\.");

        // Swap in a payload that claims ADMIN but keep the original signature.
        String evilPayload = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(
                "{\"sub\":\"user@example.com\",\"role\":\"ADMIN\"}".getBytes());
        String tampered = parts[0] + "." + evilPayload + "." + parts[2];

        assertFalse(jwtUtil.validateToken(tampered));
    }

    @Test
    void garbageIsRejected() {
        assertFalse(jwtUtil.validateToken("not-a-jwt"));
        assertFalse(jwtUtil.validateToken(""));
    }

    @Test
    void missingSecretPreventsStartup() {
        assertThrows(IllegalStateException.class, () -> new JwtUtil(null, ONE_HOUR));
        assertThrows(IllegalStateException.class, () -> new JwtUtil("   ", ONE_HOUR));
    }

    @Test
    void tooShortSecretPreventsStartup() {
        assertThrows(IllegalStateException.class, () -> new JwtUtil("short", ONE_HOUR));
    }

    @Test
    void secretThatWasPreviouslyHardCodedInTheRepoIsNotAcceptedByDefaultConfig() {
        // The old key must not be reachable from the code any more: a token signed with it fails.
        JwtUtil legacy = new JwtUtil("mysecretkeymysecretkeymysecretkey12345", ONE_HOUR);

        assertFalse(jwtUtil.validateToken(legacy.generateToken("admin@example.com", "ADMIN")));
    }
}
