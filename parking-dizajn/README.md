# Parkiraj – dizajn (referenca za frontend)

Tri ekrana iz Claude Design canvasa:

- `Main.dc.html` – početna + forma za pokretanje parking sesije (zona, vozilo, trajanje, cena)
- `Dashboard.dc.html` – aktivne sesije, nova sesija, vozila, podsetnik, istorija plaćanja
- `Status.dc.html` – povratak sa PSP-a: uspeh / čeka potvrdu / neuspeh

PSP Dashboard (PlatniMost):

- `PspKlijent.dc.html` – klijentski portal: metode plaćanja (bar jedna aktivna), transakcije, MERCHANT_ID / API ključ, povratni URL-ovi
- `PspAdmin.dc.html` – super admin: klijenti, registracija klijenta, plug-inovi, audit log
- `PspPrijava.dc.html` – prijava, MFA (Authenticator), obavezna promena lozinke pri prvoj prijavi

Format: običan HTML sa inline stilovima. `{{...}}`, `<sc-for>` i `<sc-if>` su templating
(petlje i uslovi), a podaci su u `renderVals()` u `<script>` na dnu svakog fajla.
`support.js` nije uključen – fajlovi su referenca za izgled, ne za direktno pokretanje.

## Dizajn tokeni

- Pozadina: #F3F3F0 (dashboard #E9E9E4), kartice #FFFFFF / #F7F7F4
- Tekst: #121212, sekundarni #4A4A4A, prigušeni #6B6B6B
- Akcenat: žuta #F5C842 (svetla varijanta #FFF6D6)
- Status: uspeh #DDF2E5 / #1F6B40, greška #FBE3DA / #9A3412
- Fontovi: Space Grotesk (naslovi, brojevi), Inter (tekst)
- Dugmad: pill (border-radius 999px), crna primarna, min visina 44px
- Kartice: radius 20–28px, border #E2E2DC
