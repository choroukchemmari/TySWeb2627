import { Routes } from '@angular/router';
import { LoginComponent } from './login/login.component';
import { RegistroComponent } from './registro/registro.component';
import { MenuComponent } from './menu/menu.component';
import { RecuperarComponent } from './recuperar/recuperar.component';
import { NuevaPasswordComponent } from './nueva-password/nueva-password.component';
import { authGuard } from './auth.guard';
import { ActivarDosFactoresComponent } from './activar-dos-factores/activar-dos-factores.component';
import { VerificarCodigoComponent } from './verificar-codigo/verificar-codigo.component';

export const routes: Routes = [
  { path: 'login', component: LoginComponent },
  { path: 'registro', component: RegistroComponent },
  { path: 'recuperar', component: RecuperarComponent },
  { path: 'nueva-password', component: NuevaPasswordComponent },
  { path: 'activar-dos-factores', component: ActivarDosFactoresComponent },
  { path: 'verificar-codigo', component: VerificarCodigoComponent },
  { path: 'menu', component: MenuComponent, canActivate: [authGuard] },
  { path: '', redirectTo: 'menu', pathMatch: 'full' },
  { path: '**', redirectTo: 'menu' }
];