package soa.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import com.fasterxml.jackson.databind.ObjectMapper;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import soa.controller.TransactionController.TransferRequest;
import soa.model.Transaction;
import soa.repo.TransactionRepo;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TransactionControllerContractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TransactionRepo transactionRepo;

    @MockitoBean
    private RestTemplate restTemplate;

    private String validJwtToken;

    @BeforeEach
    void setUp() {
        transactionRepo.deleteAll();

        var key = Keys.hmacShaKeyFor(
                "PayVaultSecretKeyForJWTAuthentication123456789".getBytes()
        );
        validJwtToken = Jwts.builder()
                .subject("alice@example.com")
                .claim("role", "USER")
                .signWith(key)
                .compact();
    }

    @Test
    @DisplayName("API Contract POST /api/transactions/transfer: successful transfer contract")
    void transferMoney_Contract_Success() throws Exception {
        // Mock downstream WalletService and LedgerService responses
        when(restTemplate.exchange(
                eq("http://WalletService/api/wallet/transfer"),
                any(),
                any(),
                eq(Object.class)
        )).thenReturn(new ResponseEntity<>(HttpStatus.OK));

        when(restTemplate.exchange(
                eq("http://LedgerService/api/ledger/create"),
                any(),
                any(),
                eq(Object.class)
        )).thenReturn(new ResponseEntity<>(HttpStatus.OK));

        TransferRequest request = new TransferRequest();
        request.setSenderId(1L);
        request.setReceiverId(2L);
        request.setAmount(100.00);

        mockMvc.perform(post("/api/transactions/transfer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))
                        .header("Authorization", "Bearer " + validJwtToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.senderId").value(1))
                .andExpect(jsonPath("$.receiverId").value(2))
                .andExpect(jsonPath("$.amount").value(100.0))
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.createdAt").exists());
    }

    @Test
    @DisplayName("API Contract GET /api/transactions: returns list of transactions")
    void getAllTransactions_Contract() throws Exception {
        Transaction t1 = new Transaction(1L, 2L, 50.0, "SUCCESS");
        Transaction t2 = new Transaction(2L, 3L, 75.0, "SUCCESS");
        transactionRepo.saveAll(List.of(t1, t2));

        mockMvc.perform(get("/api/transactions")
                        .header("Authorization", "Bearer " + validJwtToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    @DisplayName("API Contract GET /api/transactions/{id}: returns transaction details or 404")
    void getTransactionById_Contract() throws Exception {
        Transaction t = new Transaction(1L, 2L, 50.0, "SUCCESS");
        t = transactionRepo.save(t);

        // Found contract
        mockMvc.perform(get("/api/transactions/" + t.getId())
                        .header("Authorization", "Bearer " + validJwtToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(t.getId()))
                .andExpect(jsonPath("$.status").value("SUCCESS"));

        // Not found contract
        mockMvc.perform(get("/api/transactions/99999")
                        .header("Authorization", "Bearer " + validJwtToken))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("API Contract Exception Handling: invalid arguments map to 400 Bad Request")
    void invalidArguments_MapTo400() throws Exception {
        TransferRequest request = new TransferRequest();
        request.setSenderId(1L);
        request.setReceiverId(1L); // Same sender and receiver
        request.setAmount(50.0);

        mockMvc.perform(post("/api/transactions/transfer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))
                        .header("Authorization", "Bearer " + validJwtToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Sender and receiver cannot be the same"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    @DisplayName("API Contract Exception Handling: downstream insufficient balance maps to 409 Conflict")
    void downstreamInsufficientBalance_MapsTo409() throws Exception {
        when(restTemplate.exchange(
                eq("http://WalletService/api/wallet/transfer"),
                any(),
                any(),
                eq(Object.class)
        )).thenThrow(new HttpClientErrorException(HttpStatus.CONFLICT, "Insufficient balance"));

        TransferRequest request = new TransferRequest();
        request.setSenderId(1L);
        request.setReceiverId(2L);
        request.setAmount(1000.0);

        mockMvc.perform(post("/api/transactions/transfer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))
                        .header("Authorization", "Bearer " + validJwtToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value("Insufficient balance"));
    }

    @Test
    @DisplayName("API Contract Exception Handling: verification needed maps to 503 Service Unavailable")
    void verificationNeeded_MapsTo503() throws Exception {
        when(restTemplate.exchange(
                eq("http://WalletService/api/wallet/transfer"),
                any(),
                any(),
                eq(Object.class)
        )).thenThrow(new RuntimeException("Connection timeout"));

        TransferRequest request = new TransferRequest();
        request.setSenderId(1L);
        request.setReceiverId(2L);
        request.setAmount(100.0);

        mockMvc.perform(post("/api/transactions/transfer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))
                        .header("Authorization", "Bearer " + validJwtToken))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.error").value("Service Unavailable"))
                .andExpect(jsonPath("$.message").value("Transfer pending verification. Do not retry."));
    }

    @Test
    @DisplayName("API Security: unauthenticated requests are rejected")
    void unauthenticated_Rejected() throws Exception {
        mockMvc.perform(get("/api/transactions"))
                .andExpect(status().isForbidden());
    }
}
