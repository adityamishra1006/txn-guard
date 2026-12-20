import { Routes } from '@angular/router';
import {Login} from './features/auth/login/login/login';
import {Dashboard} from './features/wallet/dashboard/dashboard';
import {Register} from './features/auth/register/register';
import {Transfer} from './features/transactions/transfer/transfer';
import {Pay} from './features/transactions/pay/pay';
import {History} from './features/transactions/history/history';
import {Topup} from './features/transactions/topup/topup';

export const routes: Routes = [
  {path:'login', component:Login},
  {path:'register', component:Register },
  { path: 'dashboard', component: Dashboard },
  { path: 'transfer', component: Transfer },
  { path: 'pay', component: Pay },
  { path: 'history', component: History },
  { path: 'topup', component: Topup },
  {path:'', redirectTo:'/login', pathMatch: 'full'},
];
