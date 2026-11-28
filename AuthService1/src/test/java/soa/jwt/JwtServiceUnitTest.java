package soa.jwt;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class JwtServiceUnitTest {

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();
    }

    @Test
    @DisplayName("generateToken: creates valid JWT token containing email and role")
    void generateToken_ShouldCreateValidToken() {
        String token = jwtService.generateToken("user@example.com", "USER");

        assertThat(token).isNotBlank();
        assertThat(jwtService.validateToken(token)).isTrue();
        assertThat(jwtService.getEmailFromToken(token)).isEqualTo("user@example.com");
        assertThat(jwtService.getRoleFromToken(token)).isEqualTo("USER");
    }

    @Test
    @DisplayName("validateToken: returns false for invalid or tampered token")
    void validateToken_WithInvalidToken_ShouldReturnFalse() {
        assertThat(jwtService.validateToken("invalid.jwt.token")).isFalse();
        assertThat(jwtService.validateToken("")).isFalse();
    }
}
