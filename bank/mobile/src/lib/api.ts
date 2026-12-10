// Client for the bank's mobile API (bank/backend: /api/mobile/**). See docs/QR_PAYMENT_FLOW.md.

export type LoginResponse = {
  token: string;
  expiresAt: string;
  username: string;
  fullName: string;
};

export type Account = {
  username: string;
  fullName: string;
  accountNumber: string;
  accountNumberFormatted: string;
  balance: number;
  currency: string;
};

export type HistoryItem = {
  reference: string;
  payeeName: string;
  amount: number;
  currency: string;
  status: PaymentStatus;
  timestamp: string | null;
};

export type QrPreview = {
  valid: boolean;
  errors: string[];
  payeeAccount: string | null;
  payeeAccountFormatted: string | null;
  payeeName: string | null;
  amount: number | null;
  currency: string | null;
  purpose: string | null;
  reference: string | null;
  paymentCode: string | null;
  payable: boolean;
  reason: string | null;
};

export type PaymentStatus = 'SUCCEEDED' | 'FAILED' | 'PENDING' | 'EXPIRED';

export type PaymentResult = {
  status: PaymentStatus;
  amount: number;
  currency: string;
  payeeName: string;
  payeeAccount: string;
  reference: string;
  transactionId: string;
  timestamp: string;
  balanceAfter: number;
};

export class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly code: string,
    message: string,
  ) {
    super(message);
  }
}

const TIMEOUT_MS = 10_000;

export function normalizeBaseUrl(value: string): string {
  let url = value.trim().replace(/\/+$/, '');
  if (url && !/^https?:\/\//i.test(url)) {
    url = `http://${url}`;
  }
  return url;
}

async function request<T>(baseUrl: string, path: string, init: { method?: string; body?: unknown; token?: string }) {
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), TIMEOUT_MS);
  let response: Response;
  try {
    response = await fetch(`${baseUrl}${path}`, {
      method: init.method ?? 'GET',
      headers: {
        Accept: 'application/json',
        ...(init.body !== undefined ? { 'Content-Type': 'application/json' } : {}),
        ...(init.token ? { Authorization: `Bearer ${init.token}` } : {}),
      },
      body: init.body !== undefined ? JSON.stringify(init.body) : undefined,
      signal: controller.signal,
    });
  } catch {
    throw new ApiError(
      0,
      'network',
      `Banka nije dostupna na ${baseUrl}. Proverite adresu i da su telefon i računar na istoj mreži.`,
    );
  } finally {
    clearTimeout(timeout);
  }

  if (response.status === 204) {
    return undefined as T;
  }
  const text = await response.text();
  let body: unknown = null;
  try {
    body = text ? JSON.parse(text) : null;
  } catch {
    body = null;
  }
  if (!response.ok) {
    const error = (body ?? {}) as { code?: string; message?: string };
    throw new ApiError(response.status, error.code ?? 'error', error.message ?? `Greška ${response.status}.`);
  }
  return body as T;
}

export function createBankApi(baseUrl: string, token?: string) {
  return {
    login: (username: string, password: string) =>
      request<LoginResponse>(baseUrl, '/api/mobile/login', { method: 'POST', body: { username, password } }),
    logout: () => request<void>(baseUrl, '/api/mobile/logout', { method: 'POST', token }),
    account: () => request<Account>(baseUrl, '/api/mobile/account', { token }),
    payments: () => request<HistoryItem[]>(baseUrl, '/api/mobile/payments', { token }),
    preview: (payload: string) =>
      request<QrPreview>(baseUrl, '/api/mobile/qr/preview', { method: 'POST', body: { payload }, token }),
    pay: (payload: string) =>
      request<PaymentResult>(baseUrl, '/api/mobile/qr/pay', { method: 'POST', body: { payload }, token }),
  };
}

export type BankApi = ReturnType<typeof createBankApi>;
