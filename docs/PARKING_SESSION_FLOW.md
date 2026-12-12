# Aktiviranje parking sesije

Opisuje implementaciju "pokretanje parking sesije" i "aktiviranje parking sesije" iz specifikacije
(`parking/backend`, `parking/frontend`). Parking sistem je, iz ugla PSP-a, samo još jedan klijent (merchant)
— isti ugovor koji opisuje [docs/CARD_PAYMENT_FLOW.md](CARD_PAYMENT_FLOW.md) (`POST /api/payments`,
`GET /api/payments/{merchantOrderId}`, callback na konfigurisani `callbackUrl`).

## Dijagram sekvenci

```mermaid
sequenceDiagram
    actor K as Korisnik (browser)
    participant PFE as Parking frontend
    participant PBE as Parking backend
    participant PSP as PSP
    participant B as Acquirer banka

    K->>PFE: Bira zonu, vozilo, trajanje
    PFE->>PBE: POST /api/sessions
    PBE->>PBE: Validira pravila zone (trajanje, radno vreme naplate)
    PBE->>PBE: Racuna cenu (ZonePricing), kreira session (PENDING_PAYMENT) + session_payment (merchantOrderId)
    PBE->>PSP: POST /api/payments (MERCHANT_ID, API_KEY, AMOUNT, CURRENCY, MERCHANT_ORDER_ID, TIMESTAMP)
    PSP-->>PBE: 201 {checkoutUrl}
    PBE-->>PFE: {sessionId, checkoutUrl}
    PFE-->>K: window.location = checkoutUrl (redirect na drugi origin)

    Note over K,B: Tok plaćanja karticom/QR-om - vidi CARD_PAYMENT_FLOW.md / QR_PAYMENT_FLOW.md

    B--)PSP: Konacan status transakcije (nakon sto je upisan u PSP bazi)
    PSP--)PBE: POST {callbackUrl} = /api/psp/callback {merchantOrderId, status, globalTransactionId}
    PBE->>PSP: GET /api/payments/{merchantOrderId} (nezavisna potvrda - vidi "Pravilo" ispod)
    PSP-->>PBE: Autoritativan status
    alt SUCCEEDED
        PBE->>PBE: Aktivira sesiju (starts_at = sad, ends_at = sad + trajanje)
    else FAILED/CANCELED/ERROR/EXPIRED
        PBE->>PBE: Sesija -> PAYMENT_FAILED (bez aktivacije)
    end

    PSP-->>K: 303 redirect na successUrl/failedUrl/errorUrl (sve: parking frontend /result)
    K->>PFE: GET /result?merchantOrderId=...&status=...
    PFE->>PBE: GET /api/sessions/by-order/{merchantOrderId} (javna ruta)
    PBE->>PBE: Ako je placanje jos PENDING, ponovi proveru kod PSP-a (ista logika kao callback)
    PBE-->>PFE: Autoritativan status sesije (iz baze, ne iz query parametara)
    PFE-->>K: Prikazuje "Parking je aktivan" / "Plaćanje nije uspelo" / "Čekamo potvrdu"
```

## Pravilo za kašnjenje potvrde i neproverenog callback-a

Spec. specijalni slučaj 5 traži da "parking sistem mora moći naknadno da proveri konačan status transakcije i
uskladi stanje bez oslanjanja isključivo na redirect korisnika". [CARD_PAYMENT_FLOW.md](CARD_PAYMENT_FLOW.md)
već definiše da banka šalje notifikaciju PSP-u pre preusmerenja kupca, pa je PSP-ov konačan status uvek spreman
kada korisnik stigne na `return` rutu. Parking sistem nasleđuje tu garanciju za komunikaciju PSP ↔ banka, ali
dodaje sopstveno pravilo za sloj PSP → klijent (parking), jer **PSP danas šalje callback klijentu bez ikakvog
potpisa ili autentifikacije** (`MerchantNotifier` — običan POST, dokumentovano u
[PSP_DASHBOARD_API.md](PSP_DASHBOARD_API.md): "API još nema... autentifikaciju platnih zahteva"). Bez dodatne
provere, bilo ko ko pogodi `merchantOrderId` mogao bi POST-ovati lažan `SUCCEEDED` na `/api/psp/callback` i
aktivirati tuđu parking sesiju bez stvarnog plaćanja.

**Pravilo: parking backend nikad ne veruje `status` polju iz callback tela.** `SessionService.reconcileAndGet`
callback tretira isključivo kao signal "proveri sad" — stvarni status se uvek dobija nezavisnim pozivom
`GET /api/payments/{merchantOrderId}` (autentifikovan `X-Psp-Merchant-Id`/`X-Psp-Api-Key`, isti kredencijali
kojima je transakcija i inicijalizovana). Tek taj odgovor menja stanje sesije. Isti mehanizam se koristi i kada
korisnikov redirect uopšte ne stigne (izgubljena konekcija, zatvoren tab) — javna `GET /api/sessions/by-order/{merchantOrderId}`
ruta (zaštićena isključivo time što je `merchantOrderId` nepogodiv UUID, isti princip kao PSP-ov `checkout_token`)
pokreće identičnu proveru kad god se stranica rezultata otvori ili korisnik klikne "Proveri ponovo".

Posledice ovog pravila:

- Status transakcije se upisuje **tačno jednom** — i callback i "by-order" provera dele istu
  `reconcileAndGet` putanju, koja pod zaključanim redom (`SessionPaymentRepository.lockByMerchantOrderId`)
  menja stanje samo dok je `session_payments.status = PENDING`. Dvostruki poziv (callback stigne pa korisnik
  i sam klikne "Proveri ponovo", ili obrnuto) je bezopasan — drugi poziv zatiče već završen status i ne radi
  ništa (vidi i specijalni slučaj 4, dvostruko plaćanje/obrada).
- Lažiran callback sa pogrešnim statusom nema efekta: provereno je da POST na `/api/psp/callback` sa
  izmišljenim `status: FAILED` za već uspešno plaćenu transakciju ne menja ništa, jer se stvarni status uvek
  ponovo pita kod PSP-a.
- Ako je PSP u trenutku provere i sam nedostupan, `PspClient` baca `psp_unavailable` (502) i sesija ostaje
  `PENDING_PAYMENT` — korisnik može ponovo da proveri (specijalni slučaj 2, nedostupnost servisa tokom
  plaćanja).

## Cena i pravila zone

Spec: "Cena koja se prikazuje korisniku mora odgovarati iznosu koji se prosleđuje na plaćanje." Obračun cene
(`ZonePricing.priceFor`) i validacija pravila (trajanje unutar `min`/`max`, start unutar radnog vremena naplate
zone — `ZonePricing.validateBillingWindow`) su **jedina** mesta koja računaju iznos; ista vrednost ide u
`parking_sessions.amount`, `session_payments.amount` i `AMOUNT` polje zahteva ka PSP-u. Pokretanje sesije van
dozvoljenog trajanja ili van radnog vremena naplate zone se odbija pre bilo kakvog poziva ka PSP-u (`400
duration_out_of_range` / `400 zone_closed`).

## Rute

**Parking backend** (`parking/backend`, podrazumevano `http://127.0.0.1:8070`):

| Ruta | Pristup | Opis |
|---|---|---|
| `GET /api/zones` | Javno | Cenovnik, dozvoljeno trajanje i pravila svih aktivnih zona. |
| `POST /api/vehicles`, `GET /api/vehicles`, `DELETE /api/vehicles/{id}` | Prijavljen korisnik | CRUD vozila. |
| `POST /api/sessions` | Prijavljen korisnik | Pokreće sesiju, vraća `{sessionId, checkoutUrl}`. |
| `GET /api/sessions/active`, `GET /api/sessions/history`, `GET /api/sessions/{id}` | Prijavljen korisnik | Pregled sesija. |
| `GET /api/sessions/by-order/{merchantOrderId}` | Javno (nepogodiv UUID) | Status za stranicu rezultata; pokreće proveru kod PSP-a ako je još `PENDING`. |
| `POST /api/psp/callback` | Javno (PSP danas ne potpisuje callback) | Pokreće istu proveru kod PSP-a; telo se ne koristi kao izvor istine. |

## Van obima KT1

Produženje parking sesije i obaveštenja o isteku (drugi studenti), plaćanje kriptovalutom (moja KO stavka),
puna obrada ostalih specijalnih slučajeva (1, 3, 4, 6, 7, 8) i testiranje performansi pripadaju kasnijoj fazi
(KO) prema tabeli kontrolnih tačaka. Šema (`session_payments.type`, `parking_sessions.extension_count`) je
pripremljena za produženje, ali KT1 kreira i obrađuje isključivo `INITIAL` plaćanja.
