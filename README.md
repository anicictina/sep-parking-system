# PSP Dashboard — KT1

Lokalni PSP se sastoji od Spring Boot backenda u `psp/backend/`, Angular portala u `psp/frontend/` i PostgreSQL baze. `compose.yaml` pokreće bazu. Backend i frontend se pokreću u zasebnim PowerShell terminalima.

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

Backend učitava korenski `.env` pri pokretanju iz `psp/backend/` ili iz korena repozitorijuma. Vrednosti možeš postaviti i za trenutni PowerShell proces, na primer `$env:PSP_DB_PORT = '5432'`. Promenljive procesa imaju prednost nad `.env`. Ako je `PSP_JWT_SECRET` postavljen samo u trenutnom terminalu, upiši ga u korenski `.env` pre nego što zatvoriš terminal. Prazna vrednost iz šablona ne može da se koristi kao JWT ključ. Fajl `.env` je ignorisan u Git-u.

## 3. Pokretanje PostgreSQL baze

**Docker Compose** — prvo pokreni Docker Desktop, pa iz korena repozitorijuma pokreni:

```powershell
docker compose config --quiet
docker compose up -d --wait psp-db
docker compose ps
```

Podrazumevano se koristi port `5433` na lokalnoj adresi. PostgreSQL 18 čuva podatke u imenovanom volumenu. Promena `PSP_DB_PASSWORD` u `.env` posle inicijalizacije volumena zahteva i promenu lozinke u samom PostgreSQL-u.

**Lokalni PostgreSQL bez Dockera** — ako PostgreSQL radi na portu `5432`, kreiraj korisnika i bazu sledećim komandama. U ovom primeru se PostgreSQL administrativni nalog zove `postgres`. Ako alatke nisu u `PATH`, koristi njihovu putanju iz PostgreSQL direktorijuma `bin`.

```powershell
createuser.exe -h 127.0.0.1 -p 5432 -U postgres --pwprompt psp
createdb.exe -h 127.0.0.1 -p 5432 -U postgres -O psp psp
```

U ovom slučaju u `.env` postavi `PSP_DB_PORT=5432` i lozinku koju si uneo za korisnika `psp`. Ako korisnik i baza već postoje, koristi njihove postojeće vrednosti.

## 4. Pokretanje backenda i frontenda

Pokreni backend u prvom terminalu, iz korena repozitorijuma:

```powershell
Set-Location psp/backend
mvn.cmd spring-boot:run
```

Flyway primenjuje migracije V1–V3, a Hibernate validira šemu. Iz drugog terminala proveri endpoint `Invoke-RestMethod http://127.0.0.1:8080/actuator/health`. Očekivano stanje je `UP`.

Pokreni frontend u drugom terminalu, iz korena repozitorijuma:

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

## PSP Dashboard API

Rute, DTO modeli i statusi opisani su u dokumentaciji. [REST API za PSP Dashboard](docs/PSP_DASHBOARD_API.md)
