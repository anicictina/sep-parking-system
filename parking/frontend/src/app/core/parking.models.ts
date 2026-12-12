export interface AppUser {
  id: string;
  email: string;
  notifyMinutesBeforeExpiry: number;
}

export interface TokenResponse {
  accessToken: string;
  tokenType: 'Bearer';
  expiresIn: number;
  user: AppUser;
}

export interface Vehicle {
  id: string;
  licensePlate: string;
  createdAt: string;
}

export interface Zone {
  id: string;
  code: string;
  name: string;
  currency: string;
  pricePerHour: number;
  minDurationMinutes: number;
  maxDurationMinutes: number;
  billingStartTime: string;
  billingEndTime: string;
  maxExtensions: number;
  extensionsAllowed: boolean;
}

export type ParkingSessionStatus = 'PENDING_PAYMENT' | 'ACTIVE' | 'EXPIRED' | 'CANCELED' | 'PAYMENT_FAILED';
export type SessionPaymentStatus = 'PENDING' | 'SUCCEEDED' | 'FAILED' | 'CANCELED' | 'ERROR' | 'EXPIRED';

export interface StartSessionRequest {
  vehicleId: string;
  zoneId: string;
  durationMinutes: number;
}

export interface StartSessionResponse {
  sessionId: string;
  checkoutUrl: string;
}

export interface ParkingSessionSummary {
  id: string;
  status: ParkingSessionStatus;
  zoneCode: string;
  zoneName: string;
  licensePlate: string | null;
  amount: number;
  currency: string;
  requestedDurationMinutes: number;
  startsAt: string | null;
  endsAt: string | null;
  createdAt: string;
}

export interface SessionResult {
  merchantOrderId: string;
  paymentStatus: SessionPaymentStatus;
  sessionStatus: ParkingSessionStatus;
  zoneCode: string;
  zoneName: string;
  licensePlate: string | null;
  amount: number;
  currency: string;
  startsAt: string | null;
  endsAt: string | null;
}

export const SESSION_STATUS_LABELS: Record<ParkingSessionStatus, string> = {
  PENDING_PAYMENT: 'Čeka se plaćanje',
  ACTIVE: 'Aktivna',
  EXPIRED: 'Istekla',
  CANCELED: 'Otkazana',
  PAYMENT_FAILED: 'Plaćanje nije uspelo',
};
