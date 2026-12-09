import { Routes } from '@angular/router';
import { authGuard, guestGuard, passwordGuard, roleGuard, temporaryPasswordGuard } from './core/portal.guards';
import { LoginPage } from './identity/login.page';
import { ChangePasswordPage } from './identity/change-password.page';
import { PortalLayout } from './layout/portal-layout';
import { MerchantListPage } from './admin/merchant-list.page';
import { MerchantDetailsPage } from './admin/merchant-details.page';
import { MerchantRegistrationPage } from './admin/merchant-registration.page';
import { ProfilePage } from './merchant/profile.page';
import { MethodsPage } from './merchant/methods.page';
import { IntegrationPage } from './merchant/integration.page';

export const routes: Routes = [
  { path: 'login', component: LoginPage, canActivate: [guestGuard], title: 'Prijava | PSP Dashboard' },
  {
    path: 'change-password', component: ChangePasswordPage, canActivate: [authGuard, temporaryPasswordGuard],
    title: 'Promena lozinke | PSP Dashboard',
  },
  {
    path: 'admin', component: PortalLayout, canActivateChild: [authGuard, passwordGuard, roleGuard('SUPER_ADMIN')],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'merchants' },
      { path: 'merchants', component: MerchantListPage, title: 'Klijenti | PSP Dashboard' },
      { path: 'merchants/new', component: MerchantRegistrationPage, title: 'Registracija klijenta | PSP Dashboard' },
      { path: 'merchants/:id', component: MerchantDetailsPage, title: 'Detalji klijenta | PSP Dashboard' },
    ],
  },
  {
    path: 'merchant', component: PortalLayout, canActivateChild: [authGuard, passwordGuard, roleGuard('MERCHANT')],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'profile' },
      { path: 'profile', component: ProfilePage, title: 'Pregled klijenta | PSP Dashboard' },
      { path: 'methods', component: MethodsPage, title: 'Metode plaćanja | PSP Dashboard' },
      { path: 'integration', component: IntegrationPage, title: 'Integracija | PSP Dashboard' },
    ],
  },
  { path: '', pathMatch: 'full', redirectTo: 'login' },
  { path: '**', redirectTo: 'login' },
]
