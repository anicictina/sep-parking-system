import Constants from 'expo-constants';

/** Port the bank backend listens on (bank/backend, server.port). */
const BANK_PORT = 8090;

/**
 * During development Expo Go loads the app from the Expo server on the computer that also runs the
 * bank, so the bank is at that computer's IP on the bank's port. Returns null when there is no Expo
 * server (or it is only reachable as localhost); then the address has to be entered by hand.
 */
export function detectBankUrl(): string | null {
  const hostUri = Constants.expoConfig?.hostUri; // e.g. "192.168.0.142:8081"
  if (!hostUri) {
    return null;
  }
  const host = hostUri.split(':')[0];
  if (!host || host === 'localhost' || host === '127.0.0.1') {
    return null;
  }
  return `http://${host}:${BANK_PORT}`;
}
