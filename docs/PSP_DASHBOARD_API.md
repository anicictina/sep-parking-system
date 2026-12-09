# REST API za PSP Dashboard — KT1

Ovaj dokument opisuje portal (admin/klijent) API. Rute za plaćanje karticom (`/api/payments`, `/api/checkout/**`,
`/api/acquirer/**`) i Acquirer banku su opisane u [docs/CARD_PAYMENT_FLOW.md](CARD_PAYMENT_FLOW.md).

Podrazumevana lokalna adresa je `http://127.0.0.1:8080`. Za JSON zahteve šalji `Content-Type: application/json`. Za zaštićene rute šalji `Authorization: Bearer <accessToken>`. Podrazumevani CORS origin je `http://localhost:4200`, uz dozvoljene metode GET, POST, PUT i OPTIONS.

## Rute i statusi

| Metoda i ruta | Pristup | Uspeh | Posebni statusi |
|---|---|---|---|
| `GET /actuator/health` | Javno | `200`, stanje aplikacije | `503` kada je stanje `DOWN` |
| `POST /api/auth/login` | Javno | `200`, token i nalog | `400` neispravna polja, `401` pogrešni kredencijali ili deaktiviran nalog |
| `GET /api/auth/me` | Prijavljen korisnik | `200`, nalog | |
| `POST /api/auth/change-password` | Prijavljen korisnik u režimu prve prijave | `200`, novi token i nalog | `400` nevažeća nova ili trenutna lozinka |
| `GET /api/admin/merchants` | SUPER_ADMIN | `200`, lista sažetaka klijenata | |
| `GET /api/admin/merchants/{merchantId}` | SUPER_ADMIN | `200`, klijent, predstavnici i aktivne pretplate | `400` neispravan UUID, `404` nepoznat klijent |
| `POST /api/admin/merchants` | SUPER_ADMIN | `201`, klijent i privremena lozinka | `400` neispravna polja ili inicijalna metoda, `409` zauzet email |
| `GET /api/merchant/profile` | MERCHANT | `200`, sažetak sopstvenog klijenta | |
| `GET /api/merchant/payment-methods` | MERCHANT | `200`, aktivne i globalno dostupne metode, svaka sa poljem `code` | |
| `GET /api/merchant/payment-methods/catalog` | MERCHANT | `200`, ceo katalog sa stanjem pretplata | |
| `PUT /api/merchant/payment-methods/{code}` | MERCHANT | `200`, novo ili postojeće stanje pretplate | `400` neispravan kod ili telo, `404` pretplata za deaktivaciju ne postoji, `409` nedostupna metoda ili poslednja aktivna dostupna metoda |
| `GET /api/merchant/integration` | MERCHANT | `200`, stanje sopstvene integracije | |
| `POST /api/merchant/integration` | MERCHANT | `201`, stanje integracije i tajna pri izdavanju | `400` neispravni URL-ovi, `409` integracija već postoji |
| `PUT /api/merchant/integration` | MERCHANT | `200`, stanje sa izmenjenim URL-ovima | `400` neispravni URL-ovi, `404` integracija ne postoji |

Zaštićene rute vraćaju `401` za nedostajući, nevažeći, istekao ili poništen JWT i `403` za nedovoljna ovlašćenja. API greške sadrže `code` i `message`. Koristi stabilan `code` za prikaz poruke, na primer `password_change_required`, `last_available_method`, `payment_method_unavailable`, `integration_exists` ili `invalid_integration_url`.

## JSON ugovori

- **Prijava** prima `email` i `password`. **Promena lozinke** prima `currentPassword` i `newPassword`. Obe vraćaju `{accessToken, tokenType, expiresIn, user}`, gde je `expiresIn` izražen u sekundama. Objekat `user` i odgovor sa `/api/auth/me` imaju `{id, email, role, merchantId, mustChangePassword}`. Administrator ima `merchantId: null`.
- **Registracija** prima `{name, email, initialPaymentMethod?}` i vraća `{merchantId, userId, name, email, initialPaymentMethod, temporaryPassword}`. Kada metoda izostane, bira se prva dostupna metoda po kodu. Lozinka je dostupna samo u odgovoru na uspešnu registraciju.
- **Sažetak klijenta** je `{id, name, createdAt}`. Detalji klijenta imaju `{merchant, representatives, activePaymentMethods}`. Stavka predstavnika ima `{id, email, status, mustChangePassword, createdAt}`.
- **Metoda plaćanja** u katalogu, odgovoru na izmenu i administratorskim detaljima ima `{code, available, subscribed, active}`. `available` je globalno stanje. `subscribed: false` znači da pretplata još ne postoji. `subscribed: true, active: false` znači da postoji deaktivirana pretplata. PUT prima `{"active": true}` ili `{"active": false}`. Ponovljeni PUT na isto stanje vraća isto stanje. `CARD` i `QR` su dostupni u KT1 katalogu. `PAYPAL` i `CRYPTO` su nedostupni.
- **Integracioni URL-ovi** se šalju kao `{callbackUrl, successUrl, failedUrl, errorUrl}`. `errorUrl` je povratak za grešku ili prekinut tok. Koristi apsolutne HTTPS adrese bez korisničkih podataka, fragmenta i pristupnih tajni. U ovoj fazi PSP skladišti konfiguraciju. Pozivi prema URL-ovima pripadaju budućem platnom toku.
- **Stanje integracije** ima `{merchantId, status, apiKeyId, urls, createdAt}`. Status je `NOT_CONFIGURED`, `ACTIVE` ili `REVOKED`. Za `NOT_CONFIGURED` su `apiKeyId`, `urls` i `createdAt` jednaki `null`. POST vraća `{integration, apiSecret}`. GET i PUT vraćaju samo stanje. `merchantId` i `apiKeyId` su identifikatori, a `apiSecret` je tajna za buduću integraciju. API još nema rotaciju ključeva ni autentifikaciju platnih zahteva.

## Povezivanje Angular portala

Posle prijave koristi `user.role` za izbor portala. Ako je `mustChangePassword` postavljeno, odvedi korisnika na promenu lozinke. Zatim zameni token u klijentu novim tokenom iz odgovora. Backend sprovodi ista ograničenja. Pri isteku tokena vrati korisnika na prijavu.

Administratorski portal koristi listu, detalje i registraciju. Klijentski portal koristi profil, katalog i stanje integracije. Sve klijentske rute izvode identitet klijenta iz JWT-a, pa Angular tim rutama ne šalje ID klijenta. Posle uspešne izmene pretplate osveži stanje iz odgovora ili ponovo učitaj katalog. Prikaži privremenu lozinku i API tajnu samo iz odgovora na njihovo izdavanje i izostavi ih iz logova i telemetrije.
