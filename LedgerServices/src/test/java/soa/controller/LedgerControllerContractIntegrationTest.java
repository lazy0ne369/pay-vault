package soa.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.ObjectMapper;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import soa.dto.LedgerRequest;
import soa.model.Ledger;
import soa.repo.LedgerRepo;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LedgerControllerContractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private LedgerRepo ledgerRepo;

    private static final String SECRET = "PayVaultSecretKeyForJWTAuthentication123456789";
    private static final String INTERNAL_SECRET = "test-ledger-secret-12345";

    private String adminJwtToken;
    private String userJwtToken;

    @BeforeEach
    void setUp() {
        ledgerRepo.deleteAll();

        var key = Keys.hmacShaKeyFor(SECRET.getBytes());
        adminJwtToken = Jwts.builder()
                .subject("admin@example.com")
                .claim("role", "ADMIN")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600000))
                .signWith(key)
                .compact();

        userJwtToken = Jwts.builder()
                .subject("user@example.com")
                .claim("role", "USER")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600000))
                .signWith(key)
                .compact();
    }

    @Test
    @DisplayName("API Contract POST /api/ledger/create: creates entries with X-Internal-Secret")
    void createEntries_Contract_WithInternalSecret() throws Exception {
        LedgerRequest request = new LedgerRequest();
        request.setTransactionId(500L);
        request.setSenderId(1L);
        request.setReceiverId(2L);
        request.setAmount(new BigDecimal("120.00"));

        mockMvc.perform(post("/api/ledger/create")
                        .servletPath("/api/ledger/create")
                        .header("X-Internal-Secret", INTERNAL_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].transactionId").value(500))
                .andExpect(jsonPath("$[0].type").value("DEBIT"))
                .andExpect(jsonPath("$[0].amount").value(120.0))
                .andExpect(jsonPath("$[1].transactionId").value(500))
                .andExpect(jsonPath("$[1].type").value("CREDIT"))
                .andExpect(jsonPath("$[1].amount").value(120.0));

        assertThat(ledgerRepo.existsByTransactionId(500L)).isTrue();
    }

    @Test
    @DisplayName("API Security: POST /api/ledger/create without valid X-Internal-Secret is rejected")
    void createEntries_WithoutInternalSecret_Rejected() throws Exception {
        LedgerRequest request = new LedgerRequest();
        request.setTransactionId(501L);
        request.setSenderId(1L);
        request.setReceiverId(2L);
        request.setAmount(new BigDecimal("50.00"));

        // Missing secret
        mockMvc.perform(post("/api/ledger/create")
                        .servletPath("/api/ledger/create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());

        // Incorrect secret
        mockMvc.perform(post("/api/ledger/create")
                        .servletPath("/api/ledger/create")
                        .header("X-Internal-Secret", "wrong-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("API Contract GET /api/ledger: ADMIN can view all ledger entries, USER is denied")
    void getAllEntries_RbacContract() throws Exception {
        Ledger d = new Ledger(600L, 1L, "DEBIT", new BigDecimal("30.00"));
        Ledger c = new Ledger(600L, 2L, "CREDIT", new BigDecimal("30.00"));
        ledgerRepo.saveAll(List.of(d, c));

        // ADMIN should succeed
        mockMvc.perform(get("/api/ledger")
                        .header("Authorization", "Bearer " + adminJwtToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(2));

        // USER role should be forbidden
        mockMvc.perform(get("/api/ledger")
                        .header("Authorization", "Bearer " + userJwtToken))
                .andExpect(status().isForbidden());

        // Unauthenticated should be unauthorized
        mockMvc.perform(get("/api/ledger"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("API Contract GET /api/ledger/user/{userId}: returns user-specific entries")
    void getUserEntries_Contract() throws Exception {
        Ledger d = new Ledger(700L, 10L, "DEBIT", new BigDecimal("45.00"));
        Ledger c = new Ledger(700L, 20L, "CREDIT", new BigDecimal("45.00"));
        ledgerRepo.saveAll(List.of(d, c));

        mockMvc.perform(get("/api/ledger/user/10")
                        .header("Authorization", "Bearer " + adminJwtToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].userId").value(10))
                .andExpect(jsonPath("$[0].type").value("DEBIT"));
    }

    @Test
    @DisplayName("API Contract GET /api/ledger/transaction/{transactionId}: returns transaction entries")
    void getTransactionEntries_Contract() throws Exception {
        Ledger d = new Ledger(800L, 5L, "DEBIT", new BigDecimal("90.00"));
        Ledger c = new Ledger(800L, 6L, "CREDIT", new BigDecimal("90.00"));
        ledgerRepo.saveAll(List.of(d, c));

        mockMvc.perform(get("/api/ledger/transaction/800")
                        .header("Authorization", "Bearer " + adminJwtToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    @DisplayName("API Contract Exception Handling: duplicate transaction returns 409 Conflict")
    void duplicateTransaction_Returns409() throws Exception {
        Ledger d = new Ledger(900L, 1L, "DEBIT", new BigDecimal("25.00"));
        ledgerRepo.save(d);

        LedgerRequest request = new LedgerRequest();
        request.setTransactionId(900L);
        request.setSenderId(1L);
        request.setReceiverId(2L);
        request.setAmount(new BigDecimal("25.00"));

        mockMvc.perform(post("/api/ledger/create")
                        .servletPath("/api/ledger/create")
                        .header("X-Internal-Secret", INTERNAL_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value("Ledger entries already exist"))
                .andExpect(jsonPath("$.timestamp").exists());
    }
}
