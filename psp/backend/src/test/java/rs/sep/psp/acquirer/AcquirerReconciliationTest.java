package rs.sep.psp.acquirer;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import rs.sep.psp.audit.PortalAuditService;
import rs.sep.psp.merchant.Merchant;
import rs.sep.psp.payment.PaymentTransaction;
import rs.sep.psp.payment.PaymentTransactionRepository;
import rs.sep.psp.payment.PaymentTransactionStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The QR status check (spec. "PSP mora imati mehanizam kojim proverava konačan status QR transakcije"). */
class AcquirerReconciliationTest {

    private static final String SECRET = Base64.getEncoder().encodeToString(new byte[32]);

    private final PaymentTransactionRepository transactions = mock(PaymentTransactionRepository.class);
    private final MerchantNotifier notifier = mock(MerchantNotifier.class);
    private final PortalAuditService audit = mock(PortalAuditService.class);
    private AcquirerCallbackService callbacks;
    private PaymentTransaction transaction;

    @BeforeEach
    void setUp() throws Exception {
        callbacks = new AcquirerCallbackService(transactions, notifier, audit, SECRET);
        transaction = new PaymentTransaction(new Merchant("Parking"), "order-1", new BigDecimal("150.0000"), "RSD",
                Instant.now(), "t".repeat(43), Instant.now().plus(Duration.ofMinutes(15)));
        var select = PaymentTransaction.class.getDeclaredMethod("selectMethod", rs.sep.psp.payment.PaymentMethod.class,
                String.class, Instant.class, String.class, String.class);
        select.setAccessible(true);
        select.invoke(transaction, null, "stan-1", Instant.now(), "payment-1", "http://bank/qr/payment-1");
        when(transactions.lockByStan("stan-1")).thenReturn(Optional.of(transaction));
    }

    @Test
    void finalizesASucceededPaymentAndNotifiesTheMerchant() {
        var status = new AcquirerPaymentStatus("stan-1", "payment-1", "SUCCEEDED", "gtx-1", Instant.now());

        assertThat(callbacks.reconcile(status)).isTrue();
        assertThat(transaction.getStatus()).isEqualTo(PaymentTransactionStatus.SUCCEEDED);
        assertThat(transaction.getGlobalTransactionId()).isEqualTo("gtx-1");
        verify(notifier).notifyMerchant(transaction);
    }

    @Test
    void expiresAnUnpaidQrCode() {
        var status = new AcquirerPaymentStatus("stan-1", "payment-1", "EXPIRED", null, null);

        assertThat(callbacks.reconcile(status)).isTrue();
        assertThat(transaction.getStatus()).isEqualTo(PaymentTransactionStatus.EXPIRED);
        verify(notifier).notifyMerchant(transaction);
    }

    @Test
    void leavesAStillPendingPaymentAlone() {
        var status = new AcquirerPaymentStatus("stan-1", "payment-1", "PENDING", null, null);

        assertThat(callbacks.reconcile(status)).isFalse();
        assertThat(transaction.getStatus()).isEqualTo(PaymentTransactionStatus.PENDING);
        verify(notifier, never()).notifyMerchant(any());
    }

    @Test
    void neverOverwritesAnAlreadyFinalizedTransaction() {
        transaction.complete(PaymentTransactionStatus.FAILED, "gtx-0", Instant.now());
        var status = new AcquirerPaymentStatus("stan-1", "payment-1", "SUCCEEDED", "gtx-1", Instant.now());

        assertThat(callbacks.reconcile(status)).isFalse();
        assertThat(transaction.getStatus()).isEqualTo(PaymentTransactionStatus.FAILED);
        verify(notifier, never()).notifyMerchant(any());
    }

    @Test
    void ignoresAStatusForAnotherPaymentId() {
        var status = new AcquirerPaymentStatus("stan-1", "other-payment", "SUCCEEDED", "gtx-1", Instant.now());

        assertThat(callbacks.reconcile(status)).isFalse();
        assertThat(transaction.getStatus()).isEqualTo(PaymentTransactionStatus.PENDING);
    }
}
