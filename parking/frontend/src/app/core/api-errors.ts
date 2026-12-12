import { HttpErrorResponse } from '@angular/common/http';

const messages: Record<string, string> = {
  invalid_credentials: 'Email adresa ili lozinka nije ispravna.',
  invalid_request: 'Proverite podatke u obrascu.',
  invalid_password: 'Lozinka mora imati najmanje 12 znakova i najviše 72 UTF-8 bajta.',
  email_in_use: 'Nalog sa ovom email adresom već postoji.',
  invalid_license_plate: 'Registarska oznaka mora imati 2–16 znakova (slova, cifre, crtice).',
  vehicle_already_registered: 'Ovo vozilo je već registrovano na vašem nalogu.',
  vehicle_not_found: 'Vozilo nije pronađeno.',
  zone_not_found: 'Zona nije pronađena.',
  duration_out_of_range: 'Izabrano trajanje nije dozvoljeno za ovu zonu.',
  zone_closed: 'Ova zona trenutno ne naplaćuje parking (van radnog vremena).',
  session_not_found: 'Parking sesija nije pronađena.',
  order_not_found: 'Nalog nije pronađen.',
  psp_unavailable: 'Servis za plaćanje trenutno nije dostupan. Pokušajte ponovo.',
  access_denied: 'Nemate dozvolu za ovu radnju.',
};

export function apiError(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    const code: unknown = error.error?.code;
    if (typeof code === 'string' && Object.hasOwn(messages, code)) return messages[code];
    if (error.status === 0) return 'Parking servis trenutno nije dostupan. Pokušajte ponovo.';
    if (error.status === 401) return 'Sesija više nije važeća. Prijavite se ponovo.';
    if (error.status === 403) return 'Nemate dozvolu za ovu radnju.';
  }
  return 'Zahtev nije uspeo. Pokušajte ponovo.';
}
