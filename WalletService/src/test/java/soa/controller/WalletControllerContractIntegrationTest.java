package soa.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;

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
import soa.controller.WalletController.TransferRequest;
import soa.model.Wallet;
import soa.repo.WalletRepo;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WalletControllerContractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private WalletRepo walletRepo;

    private String validJwtToken;

    @BeforeEach
    void setUp() {
        walletRepo.deleteAll();

        // Generate test JWT token matching PayVault secret key
        var key = Keys.hmacShaKeyFor(
                "PayVaultSecretKeyForJWTAuthentication123456789".getBytes()
        );
        validJwtToken = Jwts.builder()
                .subject("testuser@example.com")
                .claim("role", "USER")
                .signWith(key)
                .compact();
    }

    @Test
    @DisplayName("API Contract POST /api/wallet/create/{userId}: creates wallet and returns schema")
    void createWallet_Contract() throws Exception {
        mockMvc.perform(post("/api/wallet/create/1")
                        .header("Authorization", "Bearer " + validJwtToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.userId").value(1))
                .andExpect(jsonPath("$.balance").value(0.0));
    }

    @Test
    @DisplayName("API Contract GET /api/wallet/{userId}: returns wallet details or 404")
    void getWallet_Contract() throws Exception {
        Wallet wallet = new Wallet(2L, new BigDecimal("350.00"));
        walletRepo.save(wallet);

        // Found contract
        mockMvc.perform(get("/api/wallet/2")
                        .header("Authorization", "Bearer " + validJwtToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(2))
                .andExpect(jsonPath("$.balance").value(350.0));

        // Not found contract (GlobalExceptionHandler format)
        mockMvc.perform(get("/api/wallet/999")
                        .header("Authorization", "Bearer " + validJwtToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Wallet not found"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    @DisplayName("API Contract POST /api/wallet/add/{userId}: adds funds and returns updated wallet")
    void addMoney_Contract() throws Exception {
        walletRepo.save(new Wallet(3L, new BigDecimal("100.00")));

        mockMvc.perform(post("/api/wallet/add/3")
                        .param("amount", "50.00")
                        .header("Authorization", "Bearer " + validJwtToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(3))
                .andExpect(jsonPath("$.balance").value(150.0));
    }

    @Test
    @DisplayName("API Contract POST /api/wallet/debit/{userId}: debits funds or returns 409 Conflict")
    void debitWallet_Contract() throws Exception {
        walletRepo.save(new Wallet(4L, new BigDecimal("200.00")));

        // Successful debit
        mockMvc.perform(post("/api/wallet/debit/4")
                        .param("amount", "75.00")
                        .header("Authorization", "Bearer " + validJwtToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(125.0));

        // Insufficient balance (409 Conflict)
        mockMvc.perform(post("/api/wallet/debit/4")
                        .param("amount", "999.00")
                        .header("Authorization", "Bearer " + validJwtToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value("Insufficient balance"));
    }

    @Test
    @DisplayName("API Contract POST /api/wallet/transfer: executes transfer and returns success contract")
    void transferMoney_Contract() throws Exception {
        walletRepo.save(new Wallet(10L, new BigDecimal("500.00")));
        walletRepo.save(new Wallet(20L, new BigDecimal("100.00")));

        TransferRequest request = new TransferRequest();
        request.setSenderId(10L);
        request.setReceiverId(20L);
        request.setAmount(new BigDecimal("150.00"));

        mockMvc.perform(post("/api/wallet/transfer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))
                        .header("Authorization", "Bearer " + validJwtToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.message").value("Money transferred successfully"))
                .andExpect(jsonPath("$.senderId").value(10))
                .andExpect(jsonPath("$.receiverId").value(20))
                .andExpect(jsonPath("$.amount").value(150.00));

        // Verify balances in repository
        assertThat(walletRepo.findByUserId(10L).getBalance()).isEqualByComparingTo(new BigDecimal("350.00"));
        assertThat(walletRepo.findByUserId(20L).getBalance()).isEqualByComparingTo(new BigDecimal("250.00"));
    }

    @Test
    @DisplayName("API Security: unauthenticated requests are rejected")
    void unauthenticated_Rejected() throws Exception {
        mockMvc.perform(get("/api/wallet/1"))
                .andExpect(status().isForbidden());
    }
}
