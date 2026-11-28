package soa.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import soa.jwt.JwtService;
import soa.model.User;
import soa.repo.UserRepo;

@ExtendWith(MockitoExtension.class)
class AuthServiceUnitTest {

    @Mock
    private UserRepo userRepo;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private AuthService authService;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User("Alice", "alice@example.com", "plainPassword", null);
        user.setId(1L);
    }

    @Test
    @DisplayName("register: encodes password, assigns ROLE USER, and saves user")
    void register_ShouldEncodePassword_AndSetRoleUser_AndSaveUser() {
        when(passwordEncoder.encode("plainPassword")).thenReturn("encodedPassword");
        when(userRepo.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User registeredUser = authService.register(user);

        assertThat(registeredUser).isNotNull();
        assertThat(registeredUser.getPassword()).isEqualTo("encodedPassword");
        assertThat(registeredUser.getRole()).isEqualTo("USER");
        verify(passwordEncoder).encode("plainPassword");
        verify(userRepo).save(user);
    }

    @Test
    @DisplayName("login: returns JWT token on valid credentials")
    void login_WhenCredentialsValid_ShouldReturnJwtToken() {
        user.setPassword("encodedPassword");
        user.setRole("USER");
        when(userRepo.findByEmail("alice@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("plainPassword", "encodedPassword")).thenReturn(true);
        when(jwtService.generateToken("alice@example.com", "USER")).thenReturn("mock.jwt.token");

        String token = authService.login("alice@example.com", "plainPassword");

        assertThat(token).isEqualTo("mock.jwt.token");
        verify(jwtService).generateToken("alice@example.com", "USER");
    }

    @Test
    @DisplayName("login: throws RuntimeException when user not found")
    void login_WhenUserNotFound_ShouldThrowException() {
        when(userRepo.findByEmail("unknown@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login("unknown@example.com", "plainPassword"))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Invalid email or password");

        verify(jwtService, never()).generateToken(any(), any());
    }

    @Test
    @DisplayName("login: throws RuntimeException when password does not match")
    void login_WhenPasswordDoesNotMatch_ShouldThrowException() {
        user.setPassword("encodedPassword");
        when(userRepo.findByEmail("alice@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrongPassword", "encodedPassword")).thenReturn(false);

        assertThatThrownBy(() -> authService.login("alice@example.com", "wrongPassword"))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Invalid email or password");

        verify(jwtService, never()).generateToken(any(), any());
    }
}
