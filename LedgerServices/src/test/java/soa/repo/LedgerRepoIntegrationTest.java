package soa.repo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import soa.model.Ledger;

@DataJpaTest
@ActiveProfiles("test")
class LedgerRepoIntegrationTest {

    @Autowired
    private LedgerRepo ledgerRepo;

    @Test
    @DisplayName("LedgerRepo: saveAll and queries by userId and transactionId")
    void saveAndQueryEntries() {
        Ledger debit = new Ledger(200L, 1L, "DEBIT", new BigDecimal("100.00"));
        Ledger credit = new Ledger(200L, 2L, "CREDIT", new BigDecimal("100.00"));

        ledgerRepo.saveAll(List.of(debit, credit));

        assertThat(ledgerRepo.existsByTransactionId(200L)).isTrue();
        assertThat(ledgerRepo.existsByTransactionId(999L)).isFalse();

        List<Ledger> byTxn = ledgerRepo.findByTransactionId(200L);
        assertThat(byTxn).hasSize(2);

        List<Ledger> byUser1 = ledgerRepo.findByUserIdOrderByCreatedAtDesc(1L);
        assertThat(byUser1).hasSize(1);
        assertThat(byUser1.get(0).getType()).isEqualTo("DEBIT");

        List<Ledger> all = ledgerRepo.findAllByOrderByCreatedAtDesc();
        assertThat(all).hasSize(2);
    }

    @Test
    @DisplayName("LedgerRepo: enforces unique constraint on (transaction_id, entry_type)")
    void uniqueConstraint_Enforced() {
        Ledger debit1 = new Ledger(300L, 1L, "DEBIT", new BigDecimal("50.00"));
        Ledger debit2 = new Ledger(300L, 1L, "DEBIT", new BigDecimal("50.00"));

        ledgerRepo.saveAndFlush(debit1);

        assertThatThrownBy(() -> ledgerRepo.saveAndFlush(debit2))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
