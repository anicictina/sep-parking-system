import * as SecureStore from 'expo-secure-store';
import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { ApiError, createBankApi, normalizeBaseUrl, type BankApi } from './api';
import { detectBankUrl } from './bankAddress';

/** Stores only an address typed by hand; otherwise the detected one is used, so a new Wi-Fi IP just works. */
const BASE_URL_KEY = 'bank.baseUrl.manual';
const TOKEN_KEY = 'bank.token';
const USER_KEY = 'bank.user';

type User = { username: string; fullName: string };

type Session = {
  ready: boolean;
  baseUrl: string;
  /** The bank address found from the Expo server, or null if it has to be entered by hand. */
  detectedUrl: string | null;
  user: User | null;
  api: BankApi;
  login: (baseUrl: string, username: string, password: string) => Promise<void>;
  logout: () => Promise<void>;
  /** Signs out locally when the bank says the token is no longer valid. Returns true if it did. */
  handleAuthError: (error: unknown) => Promise<boolean>;
};

const SessionContext = createContext<Session | null>(null);

export function SessionProvider({ children }: { children: ReactNode }) {
  const detectedUrl = useMemo(() => detectBankUrl(), []);
  const [ready, setReady] = useState(false);
  const [baseUrl, setBaseUrl] = useState(detectedUrl ?? '');
  const [token, setToken] = useState<string | null>(null);
  const [user, setUser] = useState<User | null>(null);

  useEffect(() => {
    (async () => {
      try {
        const [storedUrl, storedToken, storedUser] = await Promise.all([
          SecureStore.getItemAsync(BASE_URL_KEY),
          SecureStore.getItemAsync(TOKEN_KEY),
          SecureStore.getItemAsync(USER_KEY),
        ]);
        if (storedUrl) setBaseUrl(storedUrl);
        if (storedToken && storedUser) {
          setToken(storedToken);
          setUser(JSON.parse(storedUser) as User);
        }
      } finally {
        setReady(true);
      }
    })();
  }, []);

  const clear = useCallback(async () => {
    setToken(null);
    setUser(null);
    await Promise.all([SecureStore.deleteItemAsync(TOKEN_KEY), SecureStore.deleteItemAsync(USER_KEY)]);
  }, []);

  const login = useCallback(async (rawUrl: string, username: string, password: string) => {
    const url = normalizeBaseUrl(rawUrl);
    const response = await createBankApi(url).login(username.trim(), password);
    const signedIn = { username: response.username, fullName: response.fullName };
    await Promise.all([
      url === detectedUrl ? SecureStore.deleteItemAsync(BASE_URL_KEY) : SecureStore.setItemAsync(BASE_URL_KEY, url),
      SecureStore.setItemAsync(TOKEN_KEY, response.token),
      SecureStore.setItemAsync(USER_KEY, JSON.stringify(signedIn)),
    ]);
    setBaseUrl(url);
    setToken(response.token);
    setUser(signedIn);
  }, [detectedUrl]);

  const logout = useCallback(async () => {
    try {
      if (token) await createBankApi(baseUrl, token).logout();
    } catch {
      // Signing out locally is enough if the bank cannot be reached.
    }
    await clear();
  }, [baseUrl, token, clear]);

  const handleAuthError = useCallback(
    async (error: unknown) => {
      if (error instanceof ApiError && error.status === 401) {
        await clear();
        return true;
      }
      return false;
    },
    [clear],
  );

  const api = useMemo(() => createBankApi(baseUrl, token ?? undefined), [baseUrl, token]);

  const value = useMemo(
    () => ({ ready, baseUrl, detectedUrl, user, api, login, logout, handleAuthError }),
    [ready, baseUrl, detectedUrl, user, api, login, logout, handleAuthError],
  );
  return <SessionContext.Provider value={value}>{children}</SessionContext.Provider>;
}

export function useSession(): Session {
  const session = useContext(SessionContext);
  if (!session) {
    throw new Error('useSession must be used inside SessionProvider');
  }
  return session;
}
