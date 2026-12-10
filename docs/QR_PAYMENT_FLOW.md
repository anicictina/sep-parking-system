# Plaćanje QR kodom

Opisuje implementaciju "2. Plaćanje QR kodom" iz specifikacije. Tok je isti kao kod plaćanja karticom
([CARD_PAYMENT_FLOW.md](CARD_PAYMENT_FLOW.md)), osim koraka 4: umesto forme za unos kartice, Acquirer banka prikazuje
NBS IPS QR kôd koji kupac skenira mobilnom aplikacijom banke i plaća sa računa prijavljenog korisnika.

## Dijagram sekvenci

```mermaid
sequenceDiagram
    actor K as Kupac (browser)
    actor M as Kupac (mobilna aplikacija banke)
    participant PS as Parking sistem (klijent)
    participant PSP as PSP
    participant B as Acquirer banka
    participant FX as Kursna lista (NBS)

    PS->>PSP: POST /api/payments (MERCHANT_ID, API_KEY, AMOUNT, CURRENCY, MERCHANT_ORDER_ID, MERCHANT_TIMESTAMP)
    PSP-->>PS: 201 {checkoutUrl}
    PS-->>K: Preusmeri na checkoutUrl
    K->>PSP: POST /api/checkout/{token}/method {QR}
    PSP->>B: POST /api/psp/qr-payments (MERCHANT_ID, AMOUNT, CURRENCY, STAN, PSP_TIMESTAMP) + HMAC
    B->>FX: Prodajni kurs za CURRENCY (ako nije RSD)
    B->>B: Iznos u RSD, poziv na broj (model 97), IPS QR sadržaj
    B-->>PSP: {PAYMENT_ID, PAYMENT_URL = /qr/{paymentId}}
    PSP-->>K: redirectUrl = PAYMENT_URL
    K->>B: GET /qr/{paymentId} (QR kôd, iznos u RSD, kurs, primalac)
    loop dok nalog nije završen
        K->>B: GET /qr/{paymentId}/status
    end

    M->>B: POST /api/mobile/login
    M->>B: POST /api/mobile/qr/preview {payload} (skenirani QR)
    B-->>M: Primalac, iznos, da li je plaćanje moguće
    M->>B: POST /api/mobile/qr/pay {payload}
    B->>B: Zaključava nalog i račune, proverava da je QR identičan izdatom, jedan pokušaj
    B->>B: Rezerviše sredstva platioca, odobrava račun primaoca
    B-->>M: SUCCEEDED / FAILED
    B--)PSP: POST /api/acquirer/notifications (STAN, GLOBAL_TRANSACTION_ID, ACQUIRER_TIMESTAMP, status) + HMAC

    loop svakih PSP_QR_STATUS_POLL_INTERVAL dok je transakcija PENDING
        PSP->>B: GET /api/psp/payments/{stan}?merchantId&pspTimestamp + HMAC
        B-->>PSP: status, GLOBAL_TRANSACTION_ID, ACQUIRER_TIMESTAMP
    end
    PSP->>PSP: Konačan status (prvi od: notifikacija banke ili provera statusa)
    PSP--)PS: POST callbackUrl {merchantOrderId, status}

    K->>B: status je konačan
    B-->>K: redirect na PSP /api/acquirer/return/{paymentId}
    PSP-->>K: 303 redirect na successUrl/failedUrl/errorUrl
```

## NBS IPS QR kôd

Banka generiše kôd tipa `PR` (plaćanje primaocu), koji je moguće platiti opcijom "IPS skeniraj" iz bilo koje
mBanking aplikacije. Primer koji generiše sistem:

```
K:PR|V:01|C:1|R:999000000000000151|N:Parking servis doo Beograd|I:RSD295,06|SF:221|S:Placanje usluge|RO:9711057593833643
```

| Tag | Značenje | Pravilo validacije |
|---|---|---|
| `K` | Identifikacioni kôd | Obavezan, `PR` |
| `V` | Verzija | Obavezan, `01` |
| `C` | Znakovni skup | Obavezan, `1` (UTF-8) |
| `R` | Račun primaoca | Obavezan, 18 cifara, kontrolni broj po modulu 97 |
| `N` | Naziv primaoca | Obavezan, najviše 70 karaktera u najviše 3 reda |
| `I` | Valuta i iznos | Obavezan, `RSD<iznos>,<0–2 decimale>`, 5–18 karaktera |
| `P` | Naziv platioca | Opcion, najviše 70 karaktera |
| `SF` | Šifra plaćanja | Obavezan, 3 cifre, prva 1 ili 2 (koristi se `221`) |
| `S` | Svrha plaćanja | Opcion, najviše 35 karaktera |
| `RO` | Model i poziv na broj | Opcion, najviše 25 karaktera; za model `97` proverava se kontrolni broj |
| `RL` | Referenca platioca | Opcion, najviše 140 karaktera |

Elementi su razdvojeni znakom `|`, svaki tag se pojavljuje najviše jednom, mora imati vrednost, a drugi tagovi nisu
dozvoljeni. Pravila su proverena na zvaničnom NBS validatoru (`POST https://nbs.rs/QRcode/api/qr/v1/validate`), a
`IpsQrFormatTest` sadrži iste primere i očekuje isti ishod kao NBS. Kôd je u paketu `rs.sep.bank.qr`
(`IpsQrFormat` — generator i validator, `Mod97` — kontrolni brojevi, `QrImageRenderer` — PNG slika, ZXing, nivo
korekcije grešaka M).

Svaki nalog dobija jedinstven poziv na broj po modelu 97 (`97` + 2 kontrolne cifre + 12 nasumičnih cifara). Preko
njega banka povezuje skenirani kôd sa nalogom za plaćanje (`payment_requests.qr_reference`).

## Konverzija u RSD

NBS IPS podržava samo RSD, pa banka iznos u drugoj valuti preračunava po svom kursu u trenutku kreiranja naloga.
Kurs se preuzima sa zvanične NBS kursne liste preko `https://kurs.resenje.org/api/v1/currencies/{valuta}/rates/today`.
Podrazumevano se koristi prodajni kurs (`BANK_FX_RATE_TYPE=sell`), jer banka kupcu prodaje devize. Iznos se
zaokružuje na 2 decimale (half-up). Kurs se kešira `BANK_FX_CACHE_TTL` (podrazumevano 10 minuta). Za rad bez
interneta mogu se zadati fiksni kursevi, npr. `BANK_FX_STATIC_RATES=EUR=117.5,USD=101`.

Originalni iznos i valuta, iznos u RSD i primenjeni kurs čuvaju se na nalogu (`amount`, `currency`,
`settlement_amount`, `exchange_rate`) i prikazuju se kupcu na QR stranici. Ako kursna lista nije dostupna, banka
odbija kreiranje naloga (`503 fx_unavailable`) i PSP vraća grešku na checkout stranici. Kupac nikad ne dobija QR kôd
sa pogrešnim iznosom.

## Provera konačnog statusa (PSP)

Specifikacija traži da "PSP mora imati mehanizam kojim proverava konačan status QR transakcije i obaveštava parking
sistem". QR kôd se plaća sa telefona, odvojeno od browsera kupca, pa PSP ne zavisi samo od notifikacije banke:

- `QrStatusPoller` (`rs.sep.psp.acquirer`) na svakih `PSP_QR_STATUS_POLL_INTERVAL` (podrazumevano 5 s) uzima QR
  transakcije u statusu `PENDING` i pita banku za status po `MERCHANT_ID + STAN + PSP_TIMESTAMP` (spec. tabela 2).
- Konačan status (`SUCCEEDED`, `FAILED`, `EXPIRED`) upisuje se pod zaključanim redom transakcije, a zatim se
  obaveštava klijent (callback). Notifikacija banke i provera statusa mogu stići istovremeno, ali transakcija se
  završava samo jednom (`lockByStan`, upis samo iz `PENDING`).
- Ako banka nije dostupna, provera se ponavlja u sledećem ciklusu.

Ovim je pokriven i deo specijalnog slučaja 5 (kašnjenje potvrde) za QR: ishod ne zavisi od toga da li se kupčev
browser ikad vrati na PSP.

## Mobilna aplikacija banke — API

Specifikacija traži mobilnu aplikaciju banke kupca koja skenira QR kôd, omogućava prijavu različitih klijenata i
plaća sa računa prijavljenog korisnika. Aplikacija je u [bank/mobile](../bank/mobile/README.md) (Expo / React Native,
pokreće se na telefonu preko Expo Go). Banka za nju izlaže sledeće rute. Autentifikacija je `Authorization: Bearer
<token>`: nasumičan token od 32 bajta, u bazi se čuva samo njegov SHA-256 heš, a važi `BANK_MOBILE_SESSION_TTL`.

| Ruta | Opis |
|---|---|
| `POST /api/mobile/login` | `{username, password}` → `{token, expiresAt, username, fullName}` |
| `POST /api/mobile/logout` | Poništava token |
| `GET /api/mobile/account` | Ime, broj računa, stanje, valuta |
| `GET /api/mobile/payments` | Poslednjih 20 QR plaćanja sa računa |
| `POST /api/mobile/qr/preview` | `{payload}` → rezultat validacije, primalac, iznos, da li je plaćanje moguće i zašto nije |
| `POST /api/mobile/qr/pay` | `{payload}` → `SUCCEEDED`/`FAILED`, iznos, stanje posle plaćanja |

Demo korisnici (seed pri pokretanju banke):

| Korisnik | Lozinka | Račun | Stanje |
|---|---|---|---|
| `ana` | `Ana-Kupac-2026` | `999-0000000000101-42` | 50.000 RSD |
| `marko` | `Marko-Kupac-2026` | `999-0000000000102-39` | 100.000 RSD |
| `petar` | `Petar-Kupac-2026` | `999-0000000000103-36` | 10 RSD (nedovoljno sredstava) |

Račun primaoca je `BANK_QR_PAYEE_ACCOUNT` (podrazumevano `999-0000000000001-51`, "Parking servis doo Beograd"). Banka
ga kreira pri pokretanju i vezuje za PSP kao trgovca (`bank_merchants.payee_account_id`).

## Pravila plaćanja i zaštite

- **QR mora biti identičan izdatom.** Plaćanje se odbija (`409 qr_mismatch`) ako se skenirani sadržaj razlikuje od
  onog koji je banka izdala. Izmena iznosa, računa ili poziva na broj zato nije moguća.
- **Jedan nalog, jedan pokušaj.** Kao forma za karticu (spec. 4d), QR nalog je vremenski ograničen (`BANK_FORM_TTL`)
  i prihvata samo jedan pokušaj plaćanja. Dvostruki klik ili skeniranje na dva telefona naplaćuju se najviše jednom
  (red naloga je zaključan, `attempt_used`). Nedostatak sredstava aplikacija prikazuje već pri pregledu
  (`/qr/preview`), pre nego što korisnik potroši pokušaj.
- **Konkurentno plaćanje sa istog ili na isti račun.** Računi platioca i primaoca zaključavaju se pesimistički, uvek
  istim redosledom, da ne bi došlo do deadlock-a. Stanje ne može postati negativno, a uplate se ne gube.
- **Obaveštenje PSP-a posle commit-a.** Banka šalje notifikaciju tek pošto je plaćanje trajno upisano. PSP zato
  nikad ne dobija ishod koji je kasnije poništen.
- **Razdvojeni kanali.** `PAYMENT_ID` kartičnog naloga ne može se koristiti na QR stranici i obrnuto. Isti `STAN` ne
  može se iskoristiti za drugi kanal (`409 stan_already_used`).
- Lozinke korisnika mobilne aplikacije čuvaju se kao BCrypt heš. Prijava sa nepostojećim korisnikom traje koliko i
  prijava sa pogrešnom lozinkom.

## Rute

**PSP** — nema novih javnih ruta. QR je novi plugin (`QrPaymentPlugin`), koji checkout stranica automatski nudi
klijentima pretplaćenim na `QR`.

**Acquirer banka:**

| Ruta | Pristup | Opis |
|---|---|---|
| `POST /api/psp/qr-payments` | HMAC potpis PSP-a | Tabela 2 za QR — vraća `PAYMENT_ID` i `PAYMENT_URL` (`/qr/{paymentId}`). Idempotentno po `STAN`. |
| `GET /api/psp/payments/{stan}` | HMAC potpis PSP-a | Status (zajednički za karticu i QR). |
| `GET /qr/{paymentId}` | Javno (nepogodiv token) | Stranica sa QR kodom, iznosom u RSD, kursom i primaocem. |
| `GET /qr/{paymentId}/image.png` | Javno | QR kôd kao PNG. |
| `GET /qr/{paymentId}/status` | Javno | Status naloga i, kad je konačan, URL za povratak na PSP. |
| `/api/mobile/**` | Bearer token | API mobilne aplikacije (tabela iznad). |

## Model podataka (banka, migracija `V2`)

- `accounts.account_number` — 18-cifreni broj računa (jedinstven).
- `bank_merchants.payee_account_id` — račun koji se odobrava za QR plaćanja.
- `payment_requests`: `channel` (`CARD`/`QR`), `qr_reference`, `qr_payload`, `settlement_amount`, `exchange_rate`,
  `payee_account_id`, `payer_account_id`. Za `QR` nalog, QR kolone su obavezne (`CHECK`).
- `bank_users` — korisnici mobilne aplikacije, vezani za svoj račun.
- `mobile_sessions` — heševi aktivnih tokena.
