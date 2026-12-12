package rs.sep.parking.session;

/** Oblik tela koje PSP salje na nas callbackUrl (MerchantNotifier.notifyMerchant). Napomena: PSP danas ovaj
 * poziv ne potpisuje, pa se polje "status" namerno ne koristi kao izvor istine - vidi SessionService.reconcileAndGet,
 * koje konacan status uvek potvrdjuje direktno kod PSP-a preko autentifikovanog API-ja. */
record PspCallbackPayload(String merchantOrderId, String status, String globalTransactionId) {
}
