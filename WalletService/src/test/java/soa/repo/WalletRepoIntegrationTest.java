package soa.repo;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import soa.model.Wallet;

@DataJpaTest
@ActiveProfiles("test")
class WalletRepoIntegrationTest {

    @Autowired
    private WalletRepo walletRepo;

    @Test
    @DisplayName("WalletRepo: save, findByUserId, and findByUserIdForUpdate")
    void saveAndFindByUserId_WorksCorrectly() {
        Wallet wallet = new Wallet(5L, new BigDecimal("123.45"));
        walletRepo.save(wallet);

        Wallet found = walletRepo.findByUserId(5L);
        assertThat(found).isNotNull();
        assertThat(found.getUserId()).isEqualTo(5L);
        assertThat(found.getBalance()).isEqualByComparingTo(new BigDecimal("123.45"));

        Wallet locked = walletRepo.findByUserIdForUpdate(5L);
        assertThat(locked).isNotNull();
        assertThat(locked.getId()).isEqualTo(found.getId());
    }

    @Test
    @DisplayName("WalletRepo: returns null when wallet does not exist")
    void findByUserId_WhenNotFound_ReturnsNull() {
        Wallet found = walletRepo.findByUserId(999L);
        assertThat(found).isNull();
    }
}
