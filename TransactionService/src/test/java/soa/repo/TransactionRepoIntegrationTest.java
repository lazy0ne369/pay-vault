package soa.repo;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import soa.model.Transaction;

@DataJpaTest
@ActiveProfiles("test")
class TransactionRepoIntegrationTest {

    @Autowired
    private TransactionRepo transactionRepo;

    @Test
    @DisplayName("TransactionRepo: save, findById and findAll")
    void saveAndFindTransactions() {
        Transaction t = new Transaction(1L, 2L, 75.50, "SUCCESS");
        Transaction saved = transactionRepo.save(t);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isNotNull();

        Optional<Transaction> found = transactionRepo.findById(saved.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getAmount()).isEqualTo(75.50);
        assertThat(found.get().getStatus()).isEqualTo("SUCCESS");

        List<Transaction> list = transactionRepo.findAll();
        assertThat(list).isNotEmpty();
    }
}
