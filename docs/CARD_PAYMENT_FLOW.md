# Plaćanje karticom

Opisuje implementaciju "1. Plaćanje platnom karticom" iz specifikacije: PSP-ov API za klijente, plagabilnu
checkout stranicu, i Acquirer banku (`bank/backend`) sa formom za unos kartice.

## Dijagram sekvenci

```mermaid
sequenceDiagram
    actor K as Kupac (browser)
    participant PS as Parking sistem (klijent)
    participant PSP as PSP
    participant B as Acquirer banka

    PS->>PSP: POST /api/payments (MERCHANT_ID, API_KEY, AMOUNT, CURRENCY, MERCHANT_ORDER_ID, MERCHANT_TIMESTAMP)
    PSP->>PSP: Kreira PENDING transakciju, generiše checkout token
    PSP-->>PS: 201 {checkoutUrl}
    PS-->>K: Preusmeri na checkoutUrl

    K->>PSP: GET /api/checkout/{token}
    PSP-->>K: Ponuđene metode (CARD, ...)
    K->>PSP: POST /api/checkout/{token}/method {CARD}
    PSP->>B: POST /api/psp/payments (MERCHANT_ID, AMOUNT, CURRENCY, STAN, PSP_TIMESTAMP) + HMAC potpis
    B->>B: Validira PSP-a i MERCHANT_ID, kreira PaymentRequest
    B-->>PSP: {PAYMENT_ID, PAYMENT_URL}
    PSP-->>K: 200 {redirectUrl = PAYMENT_URL}
    K-->>B: Preusmeri na PAYMENT_URL (GET /pay/{paymentId})

    B-->>K: Forma (iznos, logoi kartica)
    K->>B: POST /pay/{paymentId} (PAN, datum, CVV, ime)
    B->>B: Validacija (Lunova formula, MM/YY, CVV) + jedan pokušaj
    B->>B: Provera kartice i stanja, rezervacija sredstava
    B->>PSP: POST /api/acquirer/notifications (STAN, GLOBAL_TRANSACTION_ID, ACQUIRER_TIMESTAMP, status) + HMAC
    PSP->>PSP: Upisuje konačan status transakcije
    PSP--)PS: POST callbackUrl {merchantOrderId, status} (asinhrono)
    B-->>K: 303 redirect na PSP /api/acquirer/return/{paymentId}
    PSP-->>K: 303 redirect na successUrl/failedUrl/errorUrl
```

## Razmena podataka (spec. tačka 1a)

Specifikacija traži procenu koji deo podataka iz tabele 1 klijent šalje sa svakim zahtevom, a koji deo PSP već
poseduje po klijentu.

| Podatak | Gde se čuva | Zašto |
|---|---|---|
| `MERCHANT_ID`, `API_KEY` | Zaglavlja `X-Psp-Merchant-Id` / `X-Psp-Api-Key` svakog zahteva | Identifikuju i autentifikuju klijenta; ne čuvaju se kao deo transakcije. |
| `AMOUNT`, `CURRENCY`, `MERCHANT_ORDER_ID`, `MERCHANT_TIMESTAMP` | Telo `POST /api/payments`, po transakciji | Specifični su za svaku kupovinu. |
| `SUCCESS_URL`, `FAILED_URL`, `ERROR_URL` | Već konfigurisani po klijentu kroz PSP Dashboard (`merchant_integrations`) | Spec. tačka 1b: ovi URL-ovi se dogovaraju unapred, ne moraju se slati uz svaki zahtev. |
| `CALLBACK_URL` (status obaveštenje) | Isto, već konfigurisan | Koristi se za asinhrono obaveštavanje klijenta (korak 6). |

## Pravilo za kašnjenje potvrde (deo specijalnog slučaja 5. i 7.)

Da bi se izbegla trka između preusmerenja korisnikovog browsera i asinhronog obaveštenja banke, banka **uvek**
šalje `POST /api/acquirer/notifications` PSP-u **pre** nego što preusmeri kupca na PSP-ovu `/api/acquirer/return`
rutu. PSP tu rutu implementira tako da čita već upisan status iz baze — nikad ne veruje parametrima iz
preusmerenja. Ovim redosledom, PSP-ov konačan status transakcije je uvek spreman kada korisnik stigne na
`return` rutu, bez obzira na to kada je korisnik zatvorio tab ili izgubio konekciju. Potpuna obrada slučaja kada
sam redosled ne stigne na vreme (npr. pad banke pre slanja notifikacije) pripada specijalnim slučajevima koji se
rešavaju u kasnijoj fazi (KO) — ovde je obezbeđen osnovni mehanizam: `GET /api/payments/{merchantOrderId}` kojim
klijent naknadno provери konačan status, i `GET /api/psp/payments/{stan}` kojim PSP može naknadno provериti
status kod banke po kombinaciji `MERCHANT_ID + STAN + PSP_TIMESTAMP` (spec. tabela 2).

## Plagabilna arhitektura

`PaymentMethodPlugin` (`rs.sep.psp.payment`) je jedini ugovor koji checkout stranica poznaje. `CardPaymentPlugin`
je prva implementacija. Novi način plaćanja (npr. QR) se dodaje kao novi `@Component` u istom paketu, bez izmene
`CheckoutService`, `CheckoutController` ili bilo koje postojeće klase — Spring ga automatski prepoznaje preko
`List<PaymentMethodPlugin>`.

## Bezbednosne kontrole specifične za plaćanje karticom

- PAN i CVV se nikad ne upisuju u bazu banke niti u logove — čuva se samo SHA-256 heš PAN-a (za pretragu) i
  poslednje 4 cifre, radi praćenja. CVV heš postoji samo na seed-ovanim test karticama (simulacija Issuer strane);
  CVV sa forme se hešira samo privremeno, u memoriji, radi poređenja.
- Poređenje heševa (API ključ, CVV) koristi `MessageDigest.isEqual` (konstantno vreme).
- Komunikacija PSP ↔ banka je potpisana HMAC-SHA256 ključem deljenim van ovog toka (`PSP_ACQUIRER_HMAC_SECRET` /
  `BANK_PSP_HMAC_SECRET`), što sprečava neovlašćenu izmenu iznosa, valute ili statusa transakcije.
- Forma za plaćanje (`GET/POST /pay/{paymentId}`) je vezana za tačno jednu transakciju, vremenski ograničena
  (`BANK_FORM_TTL`, podrazumevano 5 min) i ograničena na jedan pokušaj plaćanja (`payment_requests.attempt_used`,
  atomično postavljeno pod zaključanim redom). Iznos se renderuje server-side i nikad se ne šalje sa forme, pa ga
  korisnik ne može izmeniti.
- `GET /pay/{paymentId}` šalje `Cache-Control: no-store`.

## Rute

**PSP** (`psp/backend`):

| Ruta | Pristup | Opis |
|---|---|---|
| `POST /api/payments` | `X-Psp-Merchant-Id` / `X-Psp-Api-Key` | Inicijalizacija transakcije (tabela 1). `200` ako `merchantOrderId` već postoji (idempotentno), inače `201`. |
| `GET /api/payments/{merchantOrderId}` | `X-Psp-Merchant-Id` / `X-Psp-Api-Key` | Status transakcije — naknadna provera bez oslanjanja na redirect. |
| `GET /api/checkout/{token}` | Javno | Iznos, valuta, naziv klijenta i ponuđene metode plaćanja. |
| `POST /api/checkout/{token}/method` | Javno | Bira metodu, pokreće plugin, vraća `redirectUrl`. |
| `POST /api/acquirer/notifications` | HMAC potpis banke | Konačan status transakcije (korak 6). |
| `GET /api/acquirer/return/{paymentId}` | Javno | Preusmerava kupca na `successUrl`/`failedUrl`/`errorUrl` klijenta. |
| `GET /checkout/{token}` | Javno | Statička stranica za izbor metode plaćanja. |

**Acquirer banka** (`bank/backend`, podrazumevano `http://127.0.0.1:8090`):

| Ruta | Pristup | Opis |
|---|---|---|
| `POST /api/psp/payments` | HMAC potpis PSP-a | Tabela 2 — vraća `PAYMENT_ID` i `PAYMENT_URL`. Idempotentno po `STAN`. |
| `GET /api/psp/payments/{stan}?merchantId=&pspTimestamp=` | HMAC potpis PSP-a | Status po `MERCHANT_ID + STAN + PSP_TIMESTAMP`. |
| `GET /pay/{paymentId}` | Javno (nepogodiv token) | Forma za unos kartice. |
| `POST /pay/{paymentId}` | Javno | Obrada plaćanja — jedan pokušaj. |

## Van obima KT1

PayPal, kriptovalute, QR (drugi studenti), opšta obrada specijalnih slučajeva, PCI DSS program, MFA, visoka
dostupnost/skaliranje i testiranje performansi pripadaju kasnijoj fazi (KO) prema tabeli kontrolnih tačaka.
