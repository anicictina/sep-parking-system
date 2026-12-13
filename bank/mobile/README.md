# Mobilna aplikacija banke (SEP Banka)

Aplikacija banke kupca iz specifikacije "2. Plaćanje QR kodom". Korisnik se prijavljuje, skenira NBS IPS QR kôd sa stranice za plaćanje i plaća sa svog računa. Napravljena je u Expo-u (React Native, TypeScript, Expo SDK 58) i pokreće se na telefonu preko aplikacije **Expo Go**, bez Android Studija i Xcode-a.

| Ekran | Šta radi |
|---|---|
| Prijava | Korisničko ime i lozinka (adresa banke se određuje automatski, uz mogućnost izmene). Više korisnika, svaki plaća sa svog računa. |
| Moj račun | Ime, broj računa, stanje, poslednja plaćanja, dugme "IPS skeniraj", odjava. |
| IPS skeniraj | Kamera prepoznaje QR kôd. Sadržaj koda može i da se nalepi ručno (emulator, kamera bez fokusa). |
| Potvrda plaćanja | Banka validira kôd i prikazuje primaoca, račun, iznos, svrhu i poziv na broj. Ako plaćanje nije moguće (nedovoljno sredstava, istekao ili već plaćen kôd), prikazuje razlog i ne nudi dugme "Plati". |
| Rezultat | Uspeh ili odbijanje, ID transakcije i novo stanje. Stranica za plaćanje u browseru se istovremeno sama vraća prodavcu. |

Aplikacija koristi API banke `/api/mobile/**` ([docs/QR_PAYMENT_FLOW.md](../../docs/QR_PAYMENT_FLOW.md)). Token prijave čuva se u `expo-secure-store` (Keychain / Android Keystore).

## Pokretanje na telefonu

Telefon i računar moraju biti na **istoj Wi-Fi mreži**.

1. Na telefon instaliraj **Expo Go** iz Google Play-a ili App Store-a.

2. Omogući telefonu pristup banci. U korenskom `.env` postavi:

   ```
   BANK_HTTP_ADDRESS=0.0.0.0
   ```

   Zatim pokreni banku (`bank/backend`, `mvn.cmd spring-boot:run`) i ostale komponente iz korenskog README-a. Windows firewall mora da propusti port 8090 iz privatne mreže. U PowerShell-u pokrenutom kao administrator:

   ```powershell
   New-NetFirewallRule -DisplayName "SEP banka 8090" -Direction Inbound -Protocol TCP -LocalPort 8090 -Action Allow -Profile Private
   New-NetFirewallRule -DisplayName "SEP Expo 8081" -Direction Inbound -Protocol TCP -LocalPort 8081 -Action Allow -Profile Private
   ```

   Port 8081 je Expo server sa kog Expo Go preuzima aplikaciju.

3. Pronađi IP adresu računara (`ipconfig`, stavka "IPv4 Address" za Wi-Fi adapter, npr. `192.168.1.5`). Proveri u browseru na telefonu da `http://192.168.1.5:8090/actuator/health` vraća `{"status":"UP"}`.

4. Pokreni aplikaciju:

   ```powershell
   Set-Location bank/mobile
   npm.cmd ci
   npm.cmd start
   ```

   Terminal prikazuje QR kôd Expo servera. Na Androidu ga skeniraj iz Expo Go, a na iPhone-u običnom kamerom. Ako Windows pita za pristup mreži za Node.js, dozvoli privatne mreže.

   **iPhone:** Expo Go na iOS-u otvara projekat samo ako su Expo Go i Expo CLI prijavljeni na isti Expo nalog (besplatan, https://expo.dev/signup). Pre `npm.cmd start` pokreni `npx.cmd expo login`. Ako je nalog napravljen preko Google-a ili GitHub-a, prvo postavi lozinku na https://expo.dev/forgot-password. Kada iOS pita za "Local Network", izaberi Allow. Na iste naloge prijavljen projekat se vidi i u Expo Go pod "Development servers".

   **"This request timed out":** telefon ne dolazi do porta 8081. Osim pravila iznad, proveri da u Windows firewall-u ne postoji pravilo "Block" za "Node.js JavaScript Runtime" na privatnoj mreži (nastaje kada se Windows upit za Node.js odbije). Blokirajuće pravilo ima prednost nad dozvoljavajućim. U PowerShell-u kao administrator:

   ```powershell
   Get-NetFirewallRule -DisplayName "Node.js JavaScript Runtime" | Where-Object { $_.Action -eq "Block" } | Set-NetFirewallRule -Action Allow
   ```

5. Prijavi se kao demo korisnik. Adresu banke aplikacija sama određuje: to je IP računara sa kog Expo Go učitava aplikaciju, sa portom 8090, i prikazuje je ispod dugmeta "Prijava". Ako banka radi na drugom računaru od Expo servera, pritisni "Promeni" i upiši je ručno (npr. `http://192.168.1.5:8090`). Ako banka nije dostupna, polje za adresu se samo otvori.

   | Korisnik | Lozinka | Stanje |
   |---|---|---|
   | `ana` | `Ana-Kupac-2026` | 50.000 RSD |
   | `marko` | `Marko-Kupac-2026` | 100.000 RSD |
   | `petar` | `Petar-Kupac-2026` | 10 RSD (nedovoljno sredstava) |

## Demo plaćanja

1. Pokreni plaćanje: `powershell -ExecutionPolicy Bypass -File scripts/demo-card-payment.ps1 -Method QR -Amount 2.50 -Currency EUR` (iz korena repozitorijuma). Kada parking sistem bude gotov, plaćanje se pokreće iz njega.
2. Otvori ispisani checkout URL na računaru i izaberi "QR kod".
3. U aplikaciji pritisni "IPS skeniraj", usmeri kameru ka QR kodu na ekranu računara, proveri podatke i pritisni "Plati".
4. Stranica na računaru za nekoliko sekundi prikazuje ishod i vraća kupca prodavcu.

## Provere

```powershell
npm.cmd run typecheck
npx.cmd expo lint
npx.cmd expo-doctor
```

## Napomene

- Za KT1 aplikacija komunicira sa bankom preko HTTP-a u lokalnoj mreži. Obavezan HTTPS za ceo sistem pripada delu "Bezbednost" (KO).
- Ako kamera ne može da izoštri QR kôd sa monitora, otvori "Detalji uplate" na stranici za plaćanje, kopiraj "Sadržaj QR koda" i nalepi ga u polje na ekranu "IPS skeniraj".
