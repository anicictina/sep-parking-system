import { HttpErrorResponse } from '@angular/common/http';

const messages: Record<string, string> = {
  invalid_credentials: 'Email adresa ili lozinka nije ispravna.',
  invalid_request: 'Proverite podatke u obrascu.',
  invalid_current_password: 'Trenutna lozinka nije ispravna.',
  invalid_new_password: 'Unesite drugačiju lozinku sa najmanje 15 znakova i najviše 72 UTF-8 bajta.',
  email_in_use: 'Nalog sa ovom email adresom već postoji.',
  merchant_not_found: 'Klijent nije pronađen.',
  payment_method_unavailable: 'Ova metoda trenutno nije dostupna.',
  last_available_method: 'Najmanje jedna dostupna metoda mora ostati aktivna.',
  subscription_not_found: 'Pretplata na ovu metodu nije pronađena.',
  integration_exists: 'Kredencijali su već izdati. Ponovo učitajte stanje integracije.',
  integration_not_found: 'Integracija nije pronađena.',
  invalid_integration_url: 'Unesite ispravne HTTPS adrese bez korisničkih podataka i fragmenta.',
  password_change_required: 'Najpre promenite privremenu lozinku.',
  access_denied: 'Nemate dozvolu za ovu radnju.',
};

export function apiError(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    const code: unknown = error.error?.code;
    if (typeof code === 'string' && Object.hasOwn(messages, code)) return messages[code];
    if (error.status === 0) return 'PSP server trenutno nije dostupan. Pokušajte ponovo.';
    if (error.status === 401) return 'Sesija više nije važeća. Prijavite se ponovo.';
    if (error.status === 403) return 'Nemate dozvolu za ovu radnju.';
  }
  return 'Zahtev nije uspeo. Pokušajte ponovo.';
}
