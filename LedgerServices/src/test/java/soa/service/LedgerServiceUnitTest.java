package soa.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import soa.dto.LedgerRequest;
import soa.model.Ledger;
import soa.repo.LedgerRepo;

@ExtendWith(MockitoExtension.class)
class LedgerServiceUnitTest {

    @Mock
    private LedgerRepo ledgerRepo;

    @InjectMocks
    private LedgerService ledgerService;

    private LedgerRequest request;

    @BeforeEach
    void setUp() {
        request = new LedgerRequest();
        request.setTransactionId(100L);
        request.setSenderId(1L);
        request.setReceiverId(2L);
        request.setAmount(new BigDecimal("75.50"));
    }

    @Test
    @DisplayName("createEntries: creates DEBIT and CREDIT ledger entries and saves them")
    void createEntries_WhenValid_SavesBothEntries() {
        when(ledgerRepo.existsByTransactionId(100L)).thenReturn(false);
        when(ledgerRepo.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        List<Ledger> entries = ledgerService.createEntries(request);

        assertThat(entries).hasSize(2);

        Ledger debit = entries.get(0);
        assertThat(debit.getTransactionId()).isEqualTo(100L);
        assertThat(debit.getUserId()).isEqualTo(1L);
        assertThat(debit.getType()).isEqualTo("DEBIT");
        assertThat(debit.getAmount()).isEqualByComparingTo(new BigDecimal("75.50"));

        Ledger credit = entries.get(1);
        assertThat(credit.getTransactionId()).isEqualTo(100L);
        assertThat(credit.getUserId()).isEqualTo(2L);
        assertThat(credit.getType()).isEqualTo("CREDIT");
        assertThat(credit.getAmount()).isEqualByComparingTo(new BigDecimal("75.50"));

        verify(ledgerRepo).saveAll(anyList());
    }

    @Test
    @DisplayName("createEntries: throws IllegalStateException when entries already exist")
    void createEntries_WhenDuplicateTransaction_ThrowsException() {
        when(ledgerRepo.existsByTransactionId(100L)).thenReturn(true);

        assertThatThrownBy(() -> ledgerService.createEntries(request))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Ledger entries already exist");

        verify(ledgerRepo, never()).saveAll(anyList());
    }

    @Test
    @DisplayName("createEntries: validates IDs, amount, and sender/receiver distinctness")
    void createEntries_ValidationErrors() {
        // Invalid IDs
        request.setTransactionId(null);
        assertThatThrownBy(() -> ledgerService.createEntries(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid IDs");

        request.setTransactionId(100L);
        request.setSenderId(null);
        assertThatThrownBy(() -> ledgerService.createEntries(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid IDs");

        // Sender equals receiver
        request.setSenderId(1L);
        request.setReceiverId(1L);
        assertThatThrownBy(() -> ledgerService.createEntries(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Sender and receiver cannot be the same");

        // Invalid amount
        request.setReceiverId(2L);
        request.setAmount(null);
        assertThatThrownBy(() -> ledgerService.createEntries(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid amount");

        request.setAmount(BigDecimal.ZERO);
        assertThatThrownBy(() -> ledgerService.createEntries(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid amount");

        // More than 2 decimal places
        request.setAmount(new BigDecimal("50.123"));
        assertThatThrownBy(() -> ledgerService.createEntries(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Amount cannot have more than two decimal places");
    }

    @Test
    @DisplayName("query methods: getAllEntries, getUserEntries, getTransactionEntries delegate to repository")
    void queryMethods_DelegateCorrectly() {
        Ledger entry = new Ledger(100L, 1L, "DEBIT", new BigDecimal("50.00"));
        when(ledgerRepo.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(entry));
        when(ledgerRepo.findByUserIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(entry));
        when(ledgerRepo.findByTransactionId(100L)).thenReturn(List.of(entry));

        assertThat(ledgerService.getAllEntries()).hasSize(1);
        assertThat(ledgerService.getUserEntries(1L)).hasSize(1);
        assertThat(ledgerService.getTransactionEntries(100L)).hasSize(1);
    }
}
