import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import {
  IntegrationStatus, IntegrationUrls, IssuedIntegration, MerchantDetails, MerchantRegistered,
  MerchantRegistration, MerchantSummary, PaymentCode, PaymentMethodState,
} from './portal.models';

@Injectable({ providedIn: 'root' })
export class PortalApi {
  private readonly http = inject(HttpClient);

  merchants() {
    return this.http.get<MerchantSummary[]>('/api/admin/merchants');
  }

  merchant(id: string) {
    return this.http.get<MerchantDetails>(`/api/admin/merchants/${encodeURIComponent(id)}`);
  }

  register(data: MerchantRegistration) {
    return this.http.post<MerchantRegistered>('/api/admin/merchants', data);
  }

  profile() {
    return this.http.get<MerchantSummary>('/api/merchant/profile');
  }

  catalog() {
    return this.http.get<PaymentMethodState[]>('/api/merchant/payment-methods/catalog');
  }

  updateMethod(code: PaymentCode, active: boolean) {
    return this.http.put<PaymentMethodState>(`/api/merchant/payment-methods/${code}`, { active });
  }

  integration() {
    return this.http.get<IntegrationStatus>('/api/merchant/integration');
  }

  issueIntegration(urls: IntegrationUrls) {
    return this.http.post<IssuedIntegration>('/api/merchant/integration', urls);
  }

  updateIntegration(urls: IntegrationUrls) {
    return this.http.put<IntegrationStatus>('/api/merchant/integration', urls);
  }
}
