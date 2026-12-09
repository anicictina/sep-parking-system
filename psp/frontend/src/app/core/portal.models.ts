export type PortalRole = 'SUPER_ADMIN' | 'MERCHANT';
export type PaymentCode = 'CARD' | 'QR' | 'PAYPAL' | 'CRYPTO';

export interface PortalUser {
  id: string;
  email: string;
  role: PortalRole;
  merchantId: string | null;
  mustChangePassword: boolean;
}

export interface TokenResponse {
  accessToken: string;
  tokenType: 'Bearer';
  expiresIn: number;
  user: PortalUser;
}

export interface MerchantSummary {
  id: string;
  name: string;
  createdAt: string;
}

export interface Representative {
  id: string;
  email: string;
  status: 'ACTIVE' | 'DISABLED';
  mustChangePassword: boolean;
  createdAt: string;
}

export interface PaymentMethodState {
  code: PaymentCode;
  available: boolean;
  subscribed: boolean;
  active: boolean;
}

export interface MerchantDetails {
  merchant: MerchantSummary;
  representatives: Representative[];
  activePaymentMethods: PaymentMethodState[];
}

export interface MerchantRegistration {
  name: string;
  email: string;
  initialPaymentMethod?: PaymentCode;
}

export interface MerchantRegistered extends Required<MerchantRegistration> {
  merchantId: string;
  userId: string;
  temporaryPassword: string;
}

export interface IntegrationUrls {
  callbackUrl: string;
  successUrl: string;
  failedUrl: string;
  errorUrl: string;
}

export interface IntegrationStatus {
  merchantId: string;
  status: 'NOT_CONFIGURED' | 'ACTIVE' | 'REVOKED';
  apiKeyId: string | null;
  urls: IntegrationUrls | null;
  createdAt: string | null;
}

export interface IssuedIntegration {
  integration: IntegrationStatus;
  apiSecret: string;
}

export const PAYMENT_LABELS: Record<PaymentCode, string> = {
  CARD: 'Platna kartica',
  QR: 'QR plaćanje',
  PAYPAL: 'PayPal',
  CRYPTO: 'Kriptovalute',
};
