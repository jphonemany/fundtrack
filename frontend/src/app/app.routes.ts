import { Routes } from '@angular/router';
import { authGuard } from './core/auth.guard';
import { DashboardComponent } from './pages/dashboard.component';
import { LoginComponent } from './pages/login.component';
import { RequestDetailComponent } from './pages/request-detail.component';
import { RequestFormComponent } from './pages/request-form.component';
import { RequestListComponent } from './pages/request-list.component';

export const routes: Routes = [
  { path: 'login', component: LoginComponent, title: 'Sign in · FundTrack' },
  {
    path: '',
    canActivate: [authGuard],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
      { path: 'dashboard', component: DashboardComponent, title: 'Dashboard · FundTrack' },
      { path: 'requests', component: RequestListComponent, title: 'Requests · FundTrack' },
      { path: 'requests/new', component: RequestFormComponent, title: 'New request · FundTrack' },
      { path: 'requests/:id', component: RequestDetailComponent, title: 'Request · FundTrack' },
      { path: 'requests/:id/edit', component: RequestFormComponent, title: 'Edit request · FundTrack' },
    ],
  },
  { path: '**', redirectTo: '' },
];
