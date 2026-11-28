package soa.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import soa.model.Wallet;
import soa.repo.WalletRepo;

@ExtendWith(MockitoExtension.class)
class WalletServiceUnitTest {

    @Mock
    private WalletRepo walletRepo;

    @InjectMocks
    private WalletService walletService;

    private Wallet senderWallet;
    private Wallet receiverWallet;

    @BeforeEach
    void setUp() {
        senderWallet = new Wallet(1L, new BigDecimal("500.00"));
        senderWallet.setId(10L);

        receiverWallet = new Wallet(2L, new BigDecimal("100.00"));
        receiverWallet.setId(20L);
    }

    @Test
    @DisplayName("createWallet: creates wallet with 0.00 balance when new")
    void createWallet_WhenNewUser_CreatesAndReturnsWallet() {
        when(walletRepo.findByUserId(1L)).thenReturn(null);
        when(walletRepo.save(any(Wallet.class))).thenAnswer(invocation -> {
            Wallet w = invocation.getArgument(0);
            w.setId(100L);
            return w;
        });

        Wallet created = walletService.createWallet(1L);

        assertThat(created).isNotNull();
        assertThat(created.getUserId()).isEqualTo(1L);
        assertThat(created.getBalance()).isEqualByComparingTo(BigDecimal.ZERO);
        verify(walletRepo).save(any(Wallet.class));
    }

    @Test
    @DisplayName("createWallet: returns existing wallet if already present")
    void createWallet_WhenExistingUser_ReturnsExistingWallet() {
        when(walletRepo.findByUserId(1L)).thenReturn(senderWallet);

        Wallet wallet = walletService.createWallet(1L);

        assertThat(wallet).isSameAs(senderWallet);
        verify(walletRepo, never()).save(any(Wallet.class));
    }

    @Test
    @DisplayName("createWallet: throws exception on invalid userId")
    void createWallet_WhenUserIdInvalid_ThrowsException() {
        assertThatThrownBy(() -> walletService.createWallet(null))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Invalid user ID");

        assertThatThrownBy(() -> walletService.createWallet(0L))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Invalid user ID");

        assertThatThrownBy(() -> walletService.createWallet(-5L))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Invalid user ID");
    }

    @Test
    @DisplayName("getWallet: returns wallet when found")
    void getWallet_WhenFound_ReturnsWallet() {
        when(walletRepo.findByUserId(1L)).thenReturn(senderWallet);

        Wallet wallet = walletService.getWallet(1L);

        assertThat(wallet).isSameAs(senderWallet);
    }

    @Test
    @DisplayName("getWallet: throws exception when not found")
    void getWallet_WhenNotFound_ThrowsException() {
        when(walletRepo.findByUserId(99L)).thenReturn(null);

        assertThatThrownBy(() -> walletService.getWallet(99L))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Wallet not found");
    }

    @Test
    @DisplayName("addMoney: successfully adds money to wallet")
    void addMoney_WhenValid_IncreasesBalanceAndSaves() {
        when(walletRepo.findByUserIdForUpdate(1L)).thenReturn(senderWallet);
        when(walletRepo.save(any(Wallet.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Wallet updated = walletService.addMoney(1L, new BigDecimal("250.00"));

        assertThat(updated.getBalance()).isEqualByComparingTo(new BigDecimal("750.00"));
        verify(walletRepo).save(senderWallet);
    }

    @Test
    @DisplayName("addMoney: throws exception when amount is zero or negative")
    void addMoney_WhenAmountZeroOrNegative_ThrowsException() {
        assertThatThrownBy(() -> walletService.addMoney(1L, BigDecimal.ZERO))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Amount must be greater than zero");

        assertThatThrownBy(() -> walletService.addMoney(1L, new BigDecimal("-10.00")))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Amount must be greater than zero");
    }

    @Test
    @DisplayName("addMoney: throws exception when amount has more than two decimal places")
    void addMoney_WhenAmountHasMoreThanTwoDecimals_ThrowsException() {
        assertThatThrownBy(() -> walletService.addMoney(1L, new BigDecimal("10.555")))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Amount cannot have more than two decimal places");
    }

    @Test
    @DisplayName("debit: successfully debits wallet when balance is sufficient")
    void debit_WhenSufficientBalance_DebitsAndSaves() {
        when(walletRepo.findByUserIdForUpdate(1L)).thenReturn(senderWallet);
        when(walletRepo.save(any(Wallet.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Wallet updated = walletService.debit(1L, new BigDecimal("200.00"));

        assertThat(updated.getBalance()).isEqualByComparingTo(new BigDecimal("300.00"));
        verify(walletRepo).save(senderWallet);
    }

    @Test
    @DisplayName("debit: throws exception when balance is insufficient")
    void debit_WhenInsufficientBalance_ThrowsException() {
        when(walletRepo.findByUserIdForUpdate(1L)).thenReturn(senderWallet);

        assertThatThrownBy(() -> walletService.debit(1L, new BigDecimal("9999.00")))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Insufficient balance");

        verify(walletRepo, never()).save(any(Wallet.class));
    }

    @Test
    @DisplayName("transferMoney: atomically transfers money from sender to receiver")
    void transferMoney_WhenValid_DebitsSenderAndCreditsReceiver() {
        when(walletRepo.findByUserIdForUpdate(1L)).thenReturn(senderWallet);
        when(walletRepo.findByUserIdForUpdate(2L)).thenReturn(receiverWallet);

        walletService.transferMoney(1L, 2L, new BigDecimal("150.00"));

        assertThat(senderWallet.getBalance()).isEqualByComparingTo(new BigDecimal("350.00"));
        assertThat(receiverWallet.getBalance()).isEqualByComparingTo(new BigDecimal("250.00"));
        verify(walletRepo).save(senderWallet);
        verify(walletRepo).save(receiverWallet);
    }

    @Test
    @DisplayName("transferMoney: throws exception when sender and receiver are identical")
    void transferMoney_WhenSenderAndReceiverSame_ThrowsException() {
        assertThatThrownBy(() -> walletService.transferMoney(1L, 1L, new BigDecimal("50.00")))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Sender and receiver cannot be the same");

        verify(walletRepo, never()).save(any(Wallet.class));
    }

    @Test
    @DisplayName("transferMoney: throws exception when sender has insufficient balance")
    void transferMoney_WhenInsufficientBalance_ThrowsException() {
        when(walletRepo.findByUserIdForUpdate(1L)).thenReturn(senderWallet);
        when(walletRepo.findByUserIdForUpdate(2L)).thenReturn(receiverWallet);

        assertThatThrownBy(() -> walletService.transferMoney(1L, 2L, new BigDecimal("600.00")))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Insufficient balance");

        verify(walletRepo, never()).save(any(Wallet.class));
    }
}
