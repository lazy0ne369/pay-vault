package soa.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.ObjectMapper;

import soa.jwt.JwtService;
import soa.model.User;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthControllerContractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtService jwtService;

    @Test
    @DisplayName("API Contract POST /api/auth/register: registers user and returns created user contract")
    void register_Contract_ShouldReturnUser() throws Exception {
        User request = new User("Charlie", "charlie@example.com", "secret123", null);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Charlie"))
                .andExpect(jsonPath("$.email").value("charlie@example.com"))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.password").isString());
    }

    @Test
    @DisplayName("API Contract POST /api/auth/login: returns token, tokenType, and success message")
    void login_Contract_ShouldReturnToken() throws Exception {
        // Register first
        User user = new User("David", "david@example.com", "pass1234", null);
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(user)))
                .andExpect(status().isOk());

        // Perform login
        Map<String, String> loginRequest = Map.of(
                "email", "david@example.com",
                "password", "pass1234"
        );

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Login successful"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.token").isString())
                .andReturn();

        String responseJson = result.getResponse().getContentAsString();
        Map<?, ?> responseMap = objectMapper.readValue(responseJson, Map.class);
        String token = (String) responseMap.get("token");

        assertThat(jwtService.validateToken(token)).isTrue();
        assertThat(jwtService.getEmailFromToken(token)).isEqualTo("david@example.com");
        assertThat(jwtService.getRoleFromToken(token)).isEqualTo("USER");
    }

    @Test
    @DisplayName("API Contract GET /api/test: secures endpoint with JWT filter")
    void testEndpoint_Contract_WithAndWithoutJwt() throws Exception {
        // Unauthenticated request should be rejected
        mockMvc.perform(get("/api/test"))
                .andExpect(status().isForbidden());

        // Valid JWT token should succeed
        String validToken = jwtService.generateToken("david@example.com", "USER");
        mockMvc.perform(get("/api/test")
                        .header("Authorization", "Bearer " + validToken))
                .andExpect(status().isOk());

        // Invalid JWT token should return 401 Unauthorized
        mockMvc.perform(get("/api/test")
                        .header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());
    }
}
