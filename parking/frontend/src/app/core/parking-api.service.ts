import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import {
  AppUser, ParkingSessionSummary, SessionResult, StartSessionRequest, StartSessionResponse, Vehicle, Zone,
} from './parking.models';

@Injectable({ providedIn: 'root' })
export class ParkingApi {
  private readonly http = inject(HttpClient);

  zones() {
    return this.http.get<Zone[]>('/api/zones');
  }

  vehicles() {
    return this.http.get<Vehicle[]>('/api/vehicles');
  }

  addVehicle(licensePlate: string) {
    return this.http.post<Vehicle>('/api/vehicles', { licensePlate });
  }

  deleteVehicle(id: string) {
    return this.http.delete<void>(`/api/vehicles/${encodeURIComponent(id)}`);
  }

  startSession(request: StartSessionRequest) {
    return this.http.post<StartSessionResponse>('/api/sessions', request);
  }

  activeSessions() {
    return this.http.get<ParkingSessionSummary[]>('/api/sessions/active');
  }

  history() {
    return this.http.get<ParkingSessionSummary[]>('/api/sessions/history');
  }

  sessionByOrder(merchantOrderId: string) {
    return this.http.get<SessionResult>(`/api/sessions/by-order/${encodeURIComponent(merchantOrderId)}`);
  }

  updateNotifyPreference(notifyMinutesBeforeExpiry: number) {
    return this.http.put<AppUser>('/api/auth/notify-preference', { notifyMinutesBeforeExpiry });
  }
}
