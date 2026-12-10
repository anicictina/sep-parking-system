# PSP model podataka

Model za KT1 obuhvata klijente PSP-a, naloge portala, pretplate na metode plaćanja, integracione podatke i audit događaje. Osnovni zapis transakcije služi za usaglašavanje zajedničkog PSP API-ja.

```mermaid
erDiagram
    MERCHANTS o|--o{ PORTAL_USERS : "ima predstavnike"
    MERCHANTS ||--o{ MERCHANT_PAYMENT_METHODS : "bira metode"
    PAYMENT_METHODS ||--o{ MERCHANT_PAYMENT_METHODS : "ima pretplate"
    MERCHANTS ||--o| MERCHANT_INTEGRATIONS : "ima integraciju"
    PORTAL_USERS o|--o{ AUDIT_EVENTS : "pokrece dogadjaj"
    MERCHANTS o|--o{ AUDIT_EVENTS : "predmet dogadjaja"
    MERCHANTS ||--o{ PAYMENT_TRANSACTIONS : "inicira"
    PAYMENT_METHODS o|--o{ PAYMENT_TRANSACTIONS : "izabrana metoda"
    MERCHANT_PAYMENT_METHODS o|--o{ PAYMENT_TRANSACTIONS : "ogranicava izbor"

    MERCHANTS {
        uuid id PK
        varchar name
        timestamptz created_at
    }
    PORTAL_USERS {
        uuid id PK
        uuid merchant_id FK "NULL za super administratora"
        varchar email UK
        varchar password_hash
        varchar role
        varchar status
        boolean must_change_password
        bigint credential_version
        timestamptz created_at
    }
    PAYMENT_METHODS {
        uuid id PK
        varchar code UK
        boolean available
    }
    MERCHANT_PAYMENT_METHODS {
        uuid id PK
        uuid merchant_id FK "deo jedinstvenog para"
        uuid payment_method_id FK "deo jedinstvenog para"
        boolean active
        timestamptz created_at
    }
    MERCHANT_INTEGRATIONS {
        uuid id PK
        uuid merchant_id FK, UK
        varchar api_key_id UK
        varchar api_key_hash
        varchar status
        varchar callback_url
        varchar success_url
        varchar failed_url
        varchar error_url
        timestamptz created_at
    }
    AUDIT_EVENTS {
        uuid id PK
        uuid actor_user_id FK "opciono"
        uuid merchant_id FK "opciono"
        varchar event_type
        varchar outcome
        uuid correlation_id "opciono"
        timestamptz occurred_at
    }
    PAYMENT_TRANSACTIONS {
        uuid id PK
        uuid merchant_id FK "deo jedinstvenog para sa merchant_order_id"
        uuid payment_method_id FK "NULL pre izbora metode"
        varchar merchant_order_id
        numeric amount "19 cifara, 4 decimale"
        varchar currency
        varchar status
        timestamptz merchant_timestamp
        varchar checkout_token UK "javni token checkout stranice"
        varchar stan UK "opciono, PSP-ov STAN prema banci"
        timestamptz psp_timestamp "opciono"
        varchar payment_id UK "opciono, banka"
        varchar payment_url "opciono, banka"
        varchar global_transaction_id "opciono, banka"
        timestamptz acquirer_timestamp "opciono"
        timestamptz callback_delivered_at "opciono"
        timestamptz expires_at
        timestamptz created_at
        timestamptz updated_at
    }
```

## Pravila modela

- Flyway migracije `V1` i `V2` kreiraju šemu i inicijalizuju katalog. Migracija `V3` dodaje verziju kredencijala i tip audit događaja `ACCESS_DENIED`. Migracija `V4` dodaje kolone za plaćanje karticom, status `EXPIRED` i tip audit događaja `PAYMENT_TRANSACTION_UPDATE`. Hibernate koristi `ddl-auto: validate`. Sva polja su obavezna osim eksplicitno označenih opcionih polja. Enum vrednosti čuvaju se kao tekst i proveravaju ograničenjima `CHECK`.
- Katalog postavlja `CARD` i `QR` kao globalno dostupne metode za KT1. `PAYPAL` i `CRYPTO` su globalno nedostupni. Upit za ponudu kupcu zahteva i globalnu dostupnost i aktivnu pretplatu klijenta. Povezivanje sa konkretnim pružaocem plaćanja pripada odgovarajućoj integraciji.
- Izmena pretplate zaključava red klijenta pre čitanja pretplata i zadržava ga do kraja transakcije. Uz podrazumevanu PostgreSQL izolaciju `READ COMMITTED`, drugi zahtev za istog klijenta proverava stanje posle prethodne izmene. Registracija u istoj transakciji upisuje prvu dostupnu metodu. Buduća globalna promena dostupnosti zahteva proveru svih pogođenih klijenata.
- Novi nalog predstavnika klijenta uvek dobija `must_change_password = true`. Autorizacija proverava tu oznaku i dozvoljava poslovne funkcije tek posle uspešne promene. Promena lozinke uvećava `credential_version`, što poništava ranije izdate JWT tokene za nalog. Globalni nalog super administratora nema vezu sa klijentom. Lozinke se čuvaju kao heševi formata `{bcrypt}`.
- Integracija ima javni identifikator ključa i SHA-256 heš API tajne generisane iz 32 nasumična bajta. Klijent ima jedan integracioni zapis, a originalnu tajnu dobija samo pri izdavanju. Pri uvođenju slanja statusa treba verifikovati HTTPS odredišta, a pri autentifikaciji budućeg platnog API-ja porediti heševe u konstantnom vremenu.
- Audit dopušta događaj bez poznatog korisnika, na primer neuspelu prijavu. Zapis ima tip, ishod, vreme i opcionu korelaciju sa zahtevom. Model nema slobodno tekstualno polje za sadržaj zahteva i nema polja za kartične podatke.
- Zapis transakcije koristi pozitivan `NUMERIC(19,4)`, mapiran na `BigDecimal`, i oznaku valute od tri velika slova. Par `merchant_id` i `merchant_order_id` je jedinstven. Kada je metoda izabrana, složeni strani ključ zahteva postojanje odgovarajuće pretplate. Dostupnost i aktivnost pretplate se provaravaju pri izboru metode na checkout stranici (`V4` migracija, `rs.sep.psp.checkout`), ne samo pri registraciji. `checkout_token` je javni, nepogodiv identifikator checkout sesije; `stan`/`payment_id`/`payment_url`/`global_transaction_id`/`acquirer_timestamp` se popunjavaju tek kada je izabrana metoda plaćanja preko Acquirer banke — karticom (spec. "1. Plaćanje platnom karticom") ili QR kodom (spec. "2. Plaćanje QR kodom", [QR_PAYMENT_FLOW.md](QR_PAYMENT_FLOW.md)). Za QR transakcije koje su još `PENDING`, PSP periodično proverava status kod banke po `STAN` + `psp_timestamp`.
- Acquirer banka (`bank/backend`) je potpuno odvojen sistem sa svojom bazom (`bank_merchants`, `accounts`, `cards`, `payment_requests`). PSP i banka razmenjuju samo javne identifikatore (`MERCHANT_ID`, `STAN`, `PAYMENT_ID`) i statuse, potpisane HMAC-om — banka ne vidi parking nalog, a PSP ne vidi broj kartice.
- Indeksi pokrivaju pripadnost korisnika klijentu, veze prema platnoj metodi i pregled audit događaja po klijentu ili korisniku i vremenu. Jedinstvena ograničenja PostgreSQL podržava sopstvenim indeksima.
