# Parking model podataka

Model za KT1 obuhvata korisnike parking sistema, njihova vozila, parking zone (cenovnik i pravila) i parking
sesije sa pratećim platnim nalozima prema PSP-u. Parking sistem je potpuno odvojen sistem sa sopstvenom bazom
(`parking-db`) — PSP ne vidi ništa od ovoga, samo primа generičke pozive klijenta (spec. "PSP treba da bude
loosely-coupled sa parking sistemom").

```mermaid
erDiagram
    APP_USERS ||--o{ VEHICLES : "registruje"
    APP_USERS ||--o{ PARKING_SESSIONS : "pokrece"
    VEHICLES ||--o{ PARKING_SESSIONS : "parkira se"
    PARKING_ZONES ||--o{ PARKING_SESSIONS : "odredjuje cenu/pravila"
    PARKING_SESSIONS ||--o{ SESSION_PAYMENTS : "ima placanja"

    APP_USERS {
        uuid id PK
        varchar email UK
        varchar password_hash
        varchar status
        bigint credential_version
        int notify_minutes_before_expiry
        timestamptz created_at
    }
    VEHICLES {
        uuid id PK
        uuid user_id FK
        varchar license_plate "jedinstveno po korisniku"
        timestamptz created_at
    }
    PARKING_ZONES {
        uuid id PK
        varchar code UK
        varchar name
        varchar currency
        numeric price_per_hour
        int min_duration_minutes
        int max_duration_minutes
        time billing_start_time
        time billing_end_time
        int max_extensions "pripremljeno za KO"
        boolean extensions_allowed "pripremljeno za KO"
        boolean active
        timestamptz created_at
    }
    PARKING_SESSIONS {
        uuid id PK
        uuid user_id FK
        uuid vehicle_id FK
        uuid zone_id FK
        varchar status
        int requested_duration_minutes
        numeric amount
        varchar currency
        timestamptz starts_at "NULL dok nije aktivirana"
        timestamptz ends_at "NULL dok nije aktivirana"
        int extension_count "pripremljeno za KO"
        timestamptz created_at
        timestamptz updated_at
    }
    SESSION_PAYMENTS {
        uuid id PK
        uuid session_id FK
        varchar type "INITIAL (KT1) / EXTENSION (KO)"
        varchar merchant_order_id UK "javni, nepogodiv identifikator"
        numeric amount
        varchar currency
        varchar status
        varchar global_transaction_id "opciono, od PSP-a"
        timestamptz created_at
        timestamptz updated_at
    }
```

## Pravila modela

- Flyway migracija `V1` kreira šemu, `V2` seeduje tri demo zone (ZONA-1/2: radno vreme naplate 07–21h,
  produženje dozvoljeno; ZONA-3: bez vremenskog ograničenja, produženje nije dozvoljeno). Hibernate koristi
  `ddl-auto: validate`. Enum vrednosti se čuvaju kao tekst i proveravaju `CHECK` ograničenjima, isti pristup kao
  u PSP-ovoj šemi ([PSP_DATA_MODEL.md](PSP_DATA_MODEL.md)).
- `app_users.credential_version` prati PSP-ov obrazac revokacije JWT-a (`PortalUser`): promena uvećava verziju i
  poništava ranije izdate tokene. Za razliku od PSP-a (gde samo super admin registruje klijente), krajnji
  korisnik parking sistema se **sam registruje** — nema `must_change_password` polja jer nema privremenih
  lozinki.
- `vehicles.license_plate` je normalizovan (velika slova, bez suvišnih razmaka) pre upisa i jedinstven po
  korisniku (`uq_vehicles_user_plate`); isti korisnik ne može dva puta registrovati identičnu oznaku, ali dva
  različita korisnika mogu (npr. test podaci) — spec ne traži globalnu jedinstvenost registarske oznake.
- `parking_zones` su referentni podaci koje aplikacija samo čita u KT1 (CRUD zona od strane operatora nije u
  ovom obimu). `max_extensions`/`extensions_allowed` postoje u šemi i API odgovoru, ali ih KT1 ne koristi za
  sprečavanje produženja — to je KO stavka drugog studenta.
- `parking_sessions.status` prelazi iz `PENDING_PAYMENT` u `ACTIVE` (uspešno plaćanje) ili `PAYMENT_FAILED`
  (neuspešno), isključivo preko `ParkingSession.activate`/`markPaymentFailed`, i to samo dok je status još
  `PENDING_PAYMENT` — ponovljen poziv (npr. callback i naknadna provera oba stignu) nema efekta. `starts_at`/
  `ends_at` se upisuju tek pri aktivaciji (`CHECK` ograničenje `ck_parking_sessions_active_times` to sprovodi na
  nivou baze), nikad unapred — spec: "Neuspešno ili nedovršeno plaćanje ne sme aktivirati parking sesiju."
  `EXPIRED`/`CANCELED` statusi postoje u šemi za buduću (KO) obradu isteka/otkazivanja.
- `session_payments` čuva tačno jedan platni nalog po pokušaju; `merchant_order_id` je UUID koji parking sistem
  generiše i šalje PSP-u kao `MERCHANT_ORDER_ID` (spec. tabela 1) — isti identifikator se koristi i za javnu
  "by-order" proveru statusa, pa mora biti nepogodiv (128-bitni nasumičan UUID). Delimični unikatni indeks
  (`uq_session_payments_single_initial`, `WHERE type = 'INITIAL'`) dozvoljava tačno jedno `INITIAL` plaćanje po
  sesiji, dok više `EXTENSION` redova ostaje moguće za KO fazu. Status prelazi iz `PENDING` u konačan isključivo
  preko `applyFinalStatus`, pod zaključanim redom (`lockByMerchantOrderId`) i samo dok je još `PENDING` — isti
  obrazac idempotentnosti kao kod PSP-ove `payment_transactions` tabele.
- Indeksi pokrivaju vlasništvo nad vozilima i sesijama po korisniku (`ix_vehicles_user`,
  `ix_parking_sessions_user`), pregled aktivnih sesija po isteku (`ix_parking_sessions_status_end`) i brzu
  identifikaciju platnog naloga (`ix_session_payments_session`, jedinstveni indeks na `merchant_order_id`).
