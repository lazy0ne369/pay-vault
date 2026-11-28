package soa.jwt;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Date;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

class JwtServiceUnitTest {

    private static final String SECRET = "PayVaultSecretKeyForJWTAuthentication123456789";
    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(SECRET);
    }

    @Test
    @DisplayName("JwtService: extracts username, role and validates token")
    void tokenValidationAndClaimsExtraction() {
        var key = Keys.hmacShaKeyFor(SECRET.getBytes());
        String token = Jwts.builder()
                .subject("admin@example.com")
                .claim("role", "ADMIN")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600000))
                .signWith(key)
                .compact();

        assertThat(jwtService.validateToken(token)).isTrue();
        assertThat(jwtService.extractUsername(token)).isEqualTo("admin@example.com");
        assertThat(jwtService.extractRole(token)).isEqualTo("ADMIN");

        assertThat(jwtService.validateToken("malformed.token")).isFalse();
    }
}
