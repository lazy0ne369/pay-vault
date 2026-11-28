package soa.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import jakarta.servlet.http.HttpServletRequest;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import soa.model.Transaction;
import soa.repo.TransactionRepo;

@ExtendWith(MockitoExtension.class)
class TransactionServiceUnitTest {

    @Mock
    private TransactionRepo transactionRepo;

    @Mock
    private RestTemplate restTemplate;

    @Mock
    private HttpServletRequest httpServletRequest;

    @InjectMocks
    private TransactionService transactionService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(transactionService, "ledgerInternalSecret", "test-ledger-secret");
    }

    @Test
    @DisplayName("transferMoney: successful transfer calls WalletService and LedgerService and sets SUCCESS")
    void transferMoney_WhenSuccessful_ReturnsSuccessTransaction() {
        when(httpServletRequest.getHeader(HttpHeaders.AUTHORIZATION)).thenReturn("Bearer valid-jwt-token");
        when(transactionRepo.save(any(Transaction.class))).thenAnswer(invocation -> {
            Transaction t = invocation.getArgument(0);
            if (t.getId() == null) {
                t.setId(100L);
            }
            return t;
        });

        when(restTemplate.exchange(
                eq("http://WalletService/api/wallet/transfer"),
                eq(HttpMethod.POST),
                any(),
                eq(Object.class)
        )).thenReturn(new ResponseEntity<>(HttpStatus.OK));

        Transaction result = transactionService.transferMoney(1L, 2L, 50.00);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(100L);
        assertThat(result.getStatus()).isEqualTo("SUCCESS");
        assertThat(result.getSenderId()).isEqualTo(1L);
        assertThat(result.getReceiverId()).isEqualTo(2L);
        assertThat(result.getAmount()).isEqualTo(50.00);

        // Verify WalletService call
        verify(restTemplate).exchange(
                eq("http://WalletService/api/wallet/transfer"),
                eq(HttpMethod.POST),
                any(),
                eq(Object.class)
        );

        // Verify LedgerService call
        verify(restTemplate).exchange(
                eq("http://LedgerService/api/ledger/create"),
                eq(HttpMethod.POST),
                any(),
                eq(Object.class)
        );
    }

    @Test
    @DisplayName("transferMoney: marks FAILED when WalletService throws HttpClientErrorException")
    void transferMoney_WhenWalletServiceRejects_MarksFailedAndThrows() {
        when(httpServletRequest.getHeader(HttpHeaders.AUTHORIZATION)).thenReturn("Bearer valid-jwt-token");
        when(transactionRepo.save(any(Transaction.class))).thenAnswer(invocation -> {
            Transaction t = invocation.getArgument(0);
            if (t.getId() == null) {
                t.setId(101L);
            }
            return t;
        });

        when(restTemplate.exchange(
                eq("http://WalletService/api/wallet/transfer"),
                eq(HttpMethod.POST),
                any(),
                eq(Object.class)
        )).thenThrow(new HttpClientErrorException(HttpStatus.CONFLICT, "Insufficient balance"));

        assertThatThrownBy(() -> transactionService.transferMoney(1L, 2L, 500.00))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Transfer rejected by WalletService");

        // Verify status was saved as FAILED
        verify(transactionRepo, atLeastOnce()).save(argThat(t -> "FAILED".equals(t.getStatus())));
    }

    @Test
    @DisplayName("transferMoney: marks PENDING and throws when network error occurs")
    void transferMoney_WhenNetworkFails_MarksPendingAndThrows() {
        when(httpServletRequest.getHeader(HttpHeaders.AUTHORIZATION)).thenReturn("Bearer valid-jwt-token");
        when(transactionRepo.save(any(Transaction.class))).thenAnswer(invocation -> {
            Transaction t = invocation.getArgument(0);
            if (t.getId() == null) {
                t.setId(102L);
            }
            return t;
        });

        when(restTemplate.exchange(
                eq("http://WalletService/api/wallet/transfer"),
                eq(HttpMethod.POST),
                any(),
                eq(Object.class)
        )).thenThrow(new RuntimeException("Connection timed out"));

        assertThatThrownBy(() -> transactionService.transferMoney(1L, 2L, 50.00))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Transfer outcome requires verification");

        verify(transactionRepo, atLeastOnce()).save(argThat(t -> "PENDING".equals(t.getStatus())));
    }

    @Test
    @DisplayName("transferMoney: validates input arguments")
    void transferMoney_ValidationErrors() {
        // Null or non-positive IDs
        assertThatThrownBy(() -> transactionService.transferMoney(null, 2L, 10.0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid sender or receiver ID");

        assertThatThrownBy(() -> transactionService.transferMoney(1L, 0L, 10.0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid sender or receiver ID");

        // Sender equals receiver
        assertThatThrownBy(() -> transactionService.transferMoney(1L, 1L, 10.0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Sender and receiver cannot be the same");

        // Invalid amount
        assertThatThrownBy(() -> transactionService.transferMoney(1L, 2L, 0.0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Amount must be greater than zero");

        assertThatThrownBy(() -> transactionService.transferMoney(1L, 2L, -5.0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Amount must be greater than zero");

        // Amount with > 2 decimal places
        assertThatThrownBy(() -> transactionService.transferMoney(1L, 2L, 10.999))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Amount cannot have more than two decimal places");

        // Missing Authorization header
        when(httpServletRequest.getHeader(HttpHeaders.AUTHORIZATION)).thenReturn(null);
        assertThatThrownBy(() -> transactionService.transferMoney(1L, 2L, 10.0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Missing or invalid Bearer token");
    }

    @Test
    @DisplayName("getAllTransactions: returns all transactions")
    void getAllTransactions_ReturnsList() {
        Transaction t1 = new Transaction(1L, 2L, 20.0, "SUCCESS");
        Transaction t2 = new Transaction(2L, 3L, 30.0, "SUCCESS");
        when(transactionRepo.findAll()).thenReturn(List.of(t1, t2));

        List<Transaction> result = transactionService.getAllTransactions();

        assertThat(result).hasSize(2);
    }

    @Test
    @DisplayName("getTransactionById: returns transaction or null")
    void getTransactionById_ReturnsTransactionOrNull() {
        Transaction t = new Transaction(1L, 2L, 20.0, "SUCCESS");
        t.setId(5L);
        when(transactionRepo.findById(5L)).thenReturn(Optional.of(t));
        when(transactionRepo.findById(99L)).thenReturn(Optional.empty());

        assertThat(transactionService.getTransactionById(5L)).isEqualTo(t);
        assertThat(transactionService.getTransactionById(99L)).isNull();
    }
}
