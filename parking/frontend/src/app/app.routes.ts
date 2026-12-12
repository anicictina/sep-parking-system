import { Routes } from '@angular/router';
import { authGuard, guestGuard } from './core/parking.guards';
import { LoginPage } from './identity/login.page';
import { RegisterPage } from './identity/register.page';
import { AppLayout } from './layout/app-layout';
import { VehiclesPage } from './vehicles/vehicles.page';
import { StartSessionPage } from './parking/start-session.page';
import { ActiveSessionsPage } from './parking/active-sessions.page';
import { HistoryPage } from './parking/history.page';
import { ResultPage } from './parking/result.page';

export const routes: Routes = [
  { path: 'login', component: LoginPage, canActivate: [guestGuard], title: 'Prijava | Parking sistem' },
  { path: 'register', component: RegisterPage, canActivate: [guestGuard], title: 'Registracija | Parking sistem' },
  // Javna ruta - PSP/banka ovde preusmeravaju kupca posle plaćanja (successUrl/failedUrl/errorUrl).
  { path: 'result', component: ResultPage, title: 'Status plaćanja | Parking sistem' },
  {
    path: 'app', component: AppLayout, canActivateChild: [authGuard],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'start' },
      { path: 'start', component: StartSessionPage, title: 'Pokreni parking | Parking sistem' },
      { path: 'active', component: ActiveSessionsPage, title: 'Aktivne sesije | Parking sistem' },
      { path: 'vehicles', component: VehiclesPage, title: 'Moja vozila | Parking sistem' },
      { path: 'history', component: HistoryPage, title: 'Istorija | Parking sistem' },
    ],
  },
  { path: '', pathMatch: 'full', redirectTo: 'login' },
  { path: '**', redirectTo: 'login' },
]
