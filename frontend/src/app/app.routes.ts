import { Routes } from '@angular/router';

import { authGuard, editorGuard } from './auth/auth.guard';
import { EmployeeForm } from './employee/employee-form';
import { EmployeeList } from './employee/employee-list';
import { Insights } from './insights/insights';
import { Login } from './login/login';

export const routes: Routes = [
  { path: 'login', component: Login },
  { path: '', component: EmployeeList, canActivate: [authGuard] },
  { path: 'employees/new', component: EmployeeForm, canActivate: [authGuard, editorGuard] },
  { path: 'employees/:id/edit', component: EmployeeForm, canActivate: [authGuard, editorGuard] },
  { path: 'insights', component: Insights, canActivate: [authGuard] },
];
