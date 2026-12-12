# PSP Dashboard — KT1

Lokalni PSP se sastoji od Spring Boot backenda u `psp/backend/`, Angular portala u `psp/frontend/`, Spring Boot backenda Acquirer banke u `bank/backend/` i dve PostgreSQL baze. `compose.yaml` pokreće obe baze. PSP backend, banka i frontend se pokreću u zasebnim PowerShell terminalima.

Plaćanje karticom (spec. "1. Plaćanje platnom karticom") se demonstrira kroz tri komponente: PSP izlaže javnu stranicu za izbor načina plaćanja (`/checkout/{token}`) i server-to-server API za klijente (`/api/payments`), a Acquirer banka izlaže svoju formu za unos kartice (`/pay/{paymentId}`). Tok je opisan u [docs/CARD_PAYMENT_FLOW.md](docs/CARD_PAYMENT_FLOW.md).

Plaćanje QR kodom (spec. "2. Plaćanje QR kodom") koristi isti tok, ali banka umesto forme prikazuje NBS IPS QR kôd (`/qr/{paymentId}`). Kupac ga plaća iz mobilne aplikacije banke, a PSP sam proverava konačan status kod banke. Tok, format QR koda, konverzija u RSD i API mobilne aplikacije opisani su u [docs/QR_PAYMENT_FLOW.md](docs/QR_PAYMENT_FLOW.md).

Online parking sistem (`parking/backend`, `parking/frontend`) je, iz ugla PSP-a, samo još jedan klijent — pokreće parking sesiju, inicijalizuje transakciju kod PSP-a i aktivira sesiju tek posle nezavisno potvrđenog uspešnog plaćanja. Dijagram sekvenci, pravilo za kašnjenje potvrde i model podataka opisani su u [docs/PARKING_SESSION_FLOW.md](docs/PARKING_SESSION_FLOW.md) i [docs/PARKING_DATA_MODEL.md](docs/PARKING_DATA_MODEL.md); uputstvo za pokretanje je u koraku 8 ispod.

## 1. Provera razvojnih alata

Potrebni su JDK 21, Maven, Node.js 24 LTS i npm, uz Docker Desktop sa Compose v2 ili lokalni PostgreSQL 18.

```powershell
mvn.cmd -v
node -v
npm.cmd -v
docker compose version
```

`mvn.cmd -v` treba da prikaže Java 21. Ako koristi stariju Javu, postavi `JAVA_HOME` na instalirani JDK 21 u svakom terminalu u kom pokrećeš Maven. Sledeća putanja je primer.

```powershell
$env:JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-21.0.5.11-hotspot'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
mvn.cmd -v
```

## 2. Lokalna konfiguracija

Iz korena repozitorijuma kopiraj šablon ako `.env` još ne postoji.

```powershell
if (-not (Test-Path -LiteralPath .env)) { Copy-Item .env.example .env }
notepad.exe .env
```

Zadrži format `KLJUČ=vrednost` bez navodnika i razmaka oko znaka jednakosti. Koristi posebne nasumične vrednosti za lozinke baze, administratora i JWT ključ. Za JWT i lokalne lozinke možeš više puta pokrenuti sledeći generator. Svako pokretanje daje novu vrednost od 32 nasumična bajta kodiranu u Base64.

```powershell
$pspRandomBytes = New-Object byte[] 32
$pspRandom = [Security.Cryptography.RandomNumberGenerator]::Create()
try {
    $pspRandom.GetBytes($pspRandomBytes)
    [Convert]::ToBase64String($pspRandomBytes)
} finally {
    $pspRandom.Dispose()
}
```

| Promenljiva | Vrednost |
|---|---|
| `PSP_DB_NAME`, `PSP_DB_USER` | Podrazumevano `psp` i `psp`. |
| `PSP_DB_HOST`, `PSP_DB_PORT` | Podrazumevano `127.0.0.1` i `5433`. Za lokalni PostgreSQL koristi njegov port, obično `5432`. |
| `PSP_DB_PASSWORD` | Obavezna lozinka PostgreSQL korisnika. |
| `PSP_HTTP_PORT` | Podrazumevano `8080`. Ako ga promeniš, ažuriraj i cilj u `psp/frontend/proxy.conf.json`. |
| `PSP_JWT_SECRET` | Obavezna Base64 vrednost od najmanje 32 nasumična bajta. Promena ključa poništava prethodno izdate JWT-ove. |
| `PSP_JWT_ISSUER`, `PSP_JWT_TTL` | Podrazumevano `https://psp.local` i `15m`. Dozvoljen TTL je od `1m` do `60m`. |
| `PSP_ADMIN_EMAIL`, `PSP_ADMIN_PASSWORD` | Važeća email adresa i lozinka za prvo pokretanje na praznoj bazi. Lozinka ima najmanje 15 znakova i najviše 72 UTF-8 bajta. Posle kreiranja super administratora ukloni ove vrednosti iz lokalne konfiguracije. |
| `PSP_CORS_ORIGIN` | Podrazumevano `http://localhost:4200`. Za direktne zahteve iz drugog frontend origina podesi njegovu konkretnu adresu. |
| `PSP_PUBLIC_BASE_URL` | Podrazumevano `http://127.0.0.1:8080`. Koristi se za checkout URL koji PSP vraća klijentu. |
| `PSP_CHECKOUT_TTL` | Podrazumevano `15m`. Vreme važenja checkout sesije dok kupac ne izabere način plaćanja. |
| `PSP_ACQUIRER_BASE_URL` | Adresa Acquirer banke, podrazumevano `http://127.0.0.1:8090`. |
| `PSP_ACQUIRER_MERCHANT_ID` | `MERCHANT_ID` koji PSP koristi prema banci (tabela 2). Mora biti identičan `BANK_PSP_MERCHANT_ID`. |
| `PSP_ACQUIRER_HMAC_SECRET` | Obavezna Base64 vrednost od najmanje 32 nasumična bajta, deljena sa bankom. Mora biti identična `BANK_PSP_HMAC_SECRET`. |
| `BANK_DB_NAME`, `BANK_DB_USER`, `BANK_DB_HOST`, `BANK_DB_PORT`, `BANK_DB_PASSWORD` | Baza banke. Podrazumevano `bank`, `bank`, `127.0.0.1`, `5434`. |
| `BANK_HTTP_PORT` | Podrazumevano `8090`. |
| `BANK_FORM_BASE_URL`, `BANK_FORM_TTL` | Adresa forme za unos kartice i vreme važenja forme (podrazumevano `5m`). |
| `BANK_PSP_MERCHANT_ID`, `BANK_PSP_HMAC_SECRET` | Isti par vrednosti kao `PSP_ACQUIRER_MERCHANT_ID` / `PSP_ACQUIRER_HMAC_SECRET` — ovo je deljeni ugovor između PSP-a i banke. |
| `BANK_PSP_NOTIFY_URL`, `BANK_PSP_RETURN_BASE_URL` | Podrazumevano `http://127.0.0.1:8080/api/acquirer/notifications` i `http://127.0.0.1:8080/api/acquirer/return` — PSP-ove rute koje banka poziva. |
| `PSP_QR_STATUS_POLL_INTERVAL` | Podrazumevano `5s`. Koliko često PSP proverava kod banke status QR transakcija koje su još `PENDING`. |
| `BANK_HTTP_ADDRESS` | Podrazumevano `127.0.0.1`. Postavi `0.0.0.0` da bi mobilna aplikacija sa telefona u istoj mreži mogla da pristupi banci. |
| `BANK_CODE` | Trocifrena oznaka banke u brojevima računa, podrazumevano `999`. |
| `BANK_QR_PAYEE_ACCOUNT`, `BANK_QR_PAYEE_NAME` | Račun i naziv primaoca u QR kodu (prodavac). Račun mora imati 18 cifara i ispravan kontrolni broj (npr. `999000000000000151`). Banka ga kreira pri pokretanju. Ako su prazni, QR plaćanje nije dostupno. |
| `BANK_QR_PAYMENT_CODE`, `BANK_QR_PURPOSE` | Šifra plaćanja (podrazumevano `221`) i svrha plaćanja u QR kodu. |
| `BANK_FX_BASE_URL`, `BANK_FX_RATE_TYPE`, `BANK_FX_CACHE_TTL` | Izvor NBS kursne liste (podrazumevano `https://kurs.resenje.org`), vrsta kursa (`sell`, `middle` ili `buy`) i trajanje keša. |
| `BANK_FX_STATIC_RATES` | Opciono, fiksni kursevi za rad bez interneta, npr. `EUR=117.5,USD=101`. |
| `BANK_MOBILE_SESSION_TTL` | Trajanje prijave u mobilnoj aplikaciji, podrazumevano `30m`. |

Oba backenda (`psp/backend/` i `bank/backend/`) učitavaju isti korenski `.env` pri pokretanju. Pošto PSP i banka moraju da se slažu oko `MERCHANT_ID` i deljenog HMAC ključa, `PSP_ACQUIRER_MERCHANT_ID`/`PSP_ACQUIRER_HMAC_SECRET` i `BANK_PSP_MERCHANT_ID`/`BANK_PSP_HMAC_SECRET` postavi na iste vrednosti. Vrednosti možeš postaviti i za trenutni PowerShell proces, na primer `$env:PSP_DB_PORT = '5432'`. Promenljive procesa imaju prednost nad `.env`. Ako je `PSP_JWT_SECRET` postavljen samo u trenutnom terminalu, upiši ga u korenski `.env` pre nego što zatvoriš terminal. Prazna vrednost iz šablona ne može da se koristi kao JWT ključ. Fajl `.env` je ignorisan u Git-u.

## 3. Pokretanje PostgreSQL baze

**Docker Compose** — prvo pokreni Docker Desktop, pa iz korena repozitorijuma pokreni:

```powershell
docker compose config --quiet
docker compose up -d --wait psp-db bank-db
docker compose ps
```

Podrazumevano se koriste portovi `5433` (PSP) i `5434` (banka) na lokalnoj adresi. PostgreSQL 18 čuva podatke u imenovanim volumenima. Promena `PSP_DB_PASSWORD`/`BANK_DB_PASSWORD` u `.env` posle inicijalizacije volumena zahteva i promenu lozinke u samom PostgreSQL-u.

**Lokalni PostgreSQL bez Dockera** — ako PostgreSQL radi na portu `5432`, kreiraj korisnika i bazu sledećim komandama. U ovom primeru se PostgreSQL administrativni nalog zove `postgres`. Ako alatke nisu u `PATH`, koristi njihovu putanju iz PostgreSQL direktorijuma `bin`.

```powershell
createuser.exe -h 127.0.0.1 -p 5432 -U postgres --pwprompt psp
createdb.exe -h 127.0.0.1 -p 5432 -U postgres -O psp psp
```

U ovom slučaju u `.env` postavi `PSP_DB_PORT=5432` i lozinku koju si uneo za korisnika `psp`. Ako korisnik i baza već postoje, koristi njihove postojeće vrednosti. Analogno kreiraj korisnika i bazu `bank` (npr. na portu `5435`) za banku i podesi `BANK_DB_PORT`/`BANK_DB_PASSWORD`.

## 4. Pokretanje backenda, banke i frontenda

Pokreni backend u prvom terminalu, iz korena repozitorijuma:

```powershell
Set-Location psp/backend
mvn.cmd spring-boot:run
```

Flyway primenjuje migracije V1–V4, a Hibernate validira šemu. Iz drugog terminala proveri endpoint `Invoke-RestMethod http://127.0.0.1:8080/actuator/health`. Očekivano stanje je `UP`.

Pokreni Acquirer banku u drugom terminalu, iz korena repozitorijuma:

```powershell
Set-Location bank/backend
mvn.cmd spring-boot:run
```

Banka pri pokretanju registruje PSP kao svog ugovorenog trgovca (iz `BANK_PSP_MERCHANT_ID`/`BANK_PSP_HMAC_SECRET`) i seeduje nekoliko test kartica radi demonstracije. Provera: `Invoke-RestMethod http://127.0.0.1:8090/actuator/health`.

| Broj kartice (PAN) | Brend | Datum | CVV | Napomena |
|---|---|---|---|---|
| `4111 1111 1111 1111` | Visa | `12/30` | `123` | Dovoljno sredstava — plaćanje uspeva |
| `5500 0000 0000 0004` | Mastercard | `12/30` | `123` | Dovoljno sredstava — plaćanje uspeva |
| `3400 000000 00009` | Amex | `12/30` | `1234` | Dovoljno sredstava — plaćanje uspeva |
| `4000 0000 0000 0002` | Visa | `12/30` | `123` | Nedovoljno sredstava — plaćanje je odbijeno |

Ime vlasnika kartice za sve test kartice je `TEST USER`. Ovo su javno poznati test brojevi kartica — nisu prave kartice.

Pokreni frontend u trećem terminalu, iz korena repozitorijuma:

```powershell
Set-Location psp/frontend
npm.cmd ci
npm.cmd start
```

Otvori [http://localhost:4200](http://localhost:4200/) i prijavi se super administratorskim nalogom. Angular prosleđuje `/api/**` na backend. Za demonstraciju registruj klijenta, prijavi se njegovom privremenom lozinkom, promeni lozinku i proveri metode i integraciju. JWT je u memoriji kartice. Odjava ga briše iz aplikacije, a osvežavanje stranice zahteva novu prijavu. Server proverava istek i verziju kredencijala JWT-a. Privremena lozinka i API tajna prikazuju se samo u odgovoru na izdavanje.

Zaustavi frontend i backend sa `Ctrl+C`. Ako koristiš Docker, iz korena pokreni `docker compose down`. Podaci ostaju u volumenu.

## 5. Build i testovi

Za testove pripremi posebnu bazu `psp_test` u vlasništvu testnog korisnika. Za podrazumevane Docker vrednosti koristi `docker compose exec psp-db createdb -U psp -O psp psp_test` iz korena. Za nativni PostgreSQL koristi `createdb.exe -h 127.0.0.1 -p 5432 -U postgres -O psp psp_test`. Podešavanje testova koristi promenljive procesa i privremenu šemu.

```powershell
# Iz psp/backend. Koristi 5432 ako testiraš sa nativnim PostgreSQL-om na tom portu.
$env:PSP_TEST_DB_URL = 'jdbc:postgresql://127.0.0.1:5433/psp_test'
$env:PSP_TEST_DB_USER = 'psp'
$env:PSP_TEST_DB_PASSWORD = Read-Host 'Lozinka testne baze'
mvn.cmd verify
```

Za produkcioni Angular build pokreni `npm.cmd run build` iz `psp/frontend/`. Pri serviranju rezultata prosledi `/api/**` na backend na istom originu, a ostale Angular rute na `index.html`.

Testovi validacije forme za plaćanje (Lunova formula, MM/YY, CVV, ime vlasnika) su čisti JUnit testovi bez potrebe za bazom:

```powershell
Set-Location bank/backend
mvn.cmd test
```

## 6. Demonstracija plaćanja karticom bez parking sistema

Parking sistem (korak 8) je sada implementiran, ali `scripts/demo-card-payment.ps1` ostaje koristan za brzu, izolovanu proveru PSP-a i banke bez podizanja celog parking sistema: odigrava ulogu PSP klijenta — registruje klijenta kod super admina, izdaje integracioni ključ i inicijalizuje transakciju.

```powershell
Set-Location ..
powershell -ExecutionPolicy Bypass -File scripts/demo-card-payment.ps1
```

Skripta ispisuje checkout URL — otvori ga u browseru, izaberi "Platna kartica" i plati jednom od test kartica iz tabele iznad.

## 7. Demonstracija plaćanja QR kodom

Ista skripta sa `-Method QR` pretplaćuje demo klijenta na QR plaćanje. Sa `-Currency EUR` se vidi i konverzija u RSD.

```powershell
powershell -ExecutionPolicy Bypass -File scripts/demo-card-payment.ps1 -Method QR -Amount 2.50 -Currency EUR
```

Otvori ispisani checkout URL i izaberi "QR kod". Banka prikazuje NBS IPS QR kôd, iznos u RSD i primenjeni kurs. Plati ga iz mobilne aplikacije banke (`bank/mobile`, pokretanje na telefonu je opisano u [bank/mobile/README.md](bank/mobile/README.md)) kao jedan od demo korisnika:

| Korisnik | Lozinka | Stanje |
|---|---|---|
| `ana` | `Ana-Kupac-2026` | 50.000 RSD |
| `marko` | `Marko-Kupac-2026` | 100.000 RSD |
| `petar` | `Petar-Kupac-2026` | 10 RSD — plaćanje je odbijeno |

Stranica sa QR kodom sama prepoznaje kada je nalog plaćen i preusmerava kupca preko PSP-a na `successUrl`/`failedUrl` klijenta. Sadržaj QR koda je ispisan ispod slike, pa se može proveriti i na [NBS validatoru](https://ips.nbs.rs/).

## 8. Parking sistem (student 3)

`parking/backend` (Spring Boot, isti stack kao PSP i banka) i `parking/frontend` (Angular) implementiraju spec. "Online parking sistem" — krajnji korisnik se registruje, dodaje vozilo, bira zonu i trajanje, plaća preko PSP-a i prati aktivnu sesiju do isteka. Parking sistem je, iz ugla PSP-a, samo još jedan klijent (merchant) — isti ugovor koji je do sada odigravala `scripts/demo-card-payment.ps1`.

Treća PostgreSQL baza (`parking-db`, port `5435`) se pokreće zajedno sa ostalima:

```powershell
docker compose up -d --wait psp-db bank-db parking-db
```

**Jednokratna registracija kod PSP-a** — pre prvog pokretanja, dok PSP backend radi, pokreni iz korena:

```powershell
powershell -ExecutionPolicy Bypass -File scripts/register-parking-merchant.ps1
```

Skripta ispisuje `PARKING_PSP_MERCHANT_ID` i `PARKING_PSP_API_SECRET` — upiši ih u `.env` i restartuj `parking/backend` ako je već pokrenut. Ponovno pokretanje skripte registruje potpuno novog klijenta (PSP nema "upsert" registraciju), pa je pokreni samo jednom i sačuvaj ispisane vrednosti.

Pokreni backend u novom terminalu, iz korena:

```powershell
Set-Location parking/backend
mvn.cmd spring-boot:run
```

Flyway primenjuje migracije i seeduje tri demo zone. Provera: `Invoke-RestMethod http://127.0.0.1:8070/actuator/health`.

Pokreni frontend u još jednom terminalu, iz korena:

```powershell
Set-Location parking/frontend
npm.cmd ci
npm.cmd start
```

Frontend namerno servira preko **HTTPS** (`ng serve --ssl`, samopotpisan sertifikat) na `https://localhost:4300` — PSP zahteva apsolutne HTTPS adrese za `successUrl`/`failedUrl`/`errorUrl`, bez izuzetka za localhost (vidi `docs/PSP_DASHBOARD_API.md`). Browser će pri prvom otvaranju prikazati upozorenje o sertifikatu — nastavi dalje ("Advanced" → "Proceed"). `PARKING_CORS_ORIGIN` u `.env` mora biti `https://localhost:4300` (ne `http://`), inače PSP backend odbija zahteve sa frontenda (CORS).

Registruj se na `https://localhost:4300/register`, dodaj vozilo, pokreni parking u jednoj od tri demo zone i plati jednom od test kartica iz tabele u koraku 4 (zone imaju radno vreme naplate — van njega sistem ispravno odbija pokretanje sesije, npr. Zona 1/2 naplaćuju 07:00–21:00, Zona 3 je bez ograničenja). Pošto PSP/banka preusmerenje posle plaćanja predstavlja punu navigaciju na drugi origin, JWT (koji je, isto kao kod PSP Dashboard-a, samo u memoriji) se gubi — stranica rezultata (`/result`) zato ne zahteva prijavu i status čita preko javnog, nepogodivog `merchantOrderId`, nezavisno potvrđenog kod PSP-a (ne iz redirect parametara).

## PSP Dashboard API

Rute, DTO modeli i statusi opisani su u dokumentaciji. [REST API za PSP Dashboard](docs/PSP_DASHBOARD_API.md)
