import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { BehaviorSubject, Observable, map, switchMap, tap } from 'rxjs';
import { RegistroRequest } from '../model/RegistroRequest';
import { LoginRequest } from '../model/LoginRequest';
import { LoginResponse } from '../model/LoginResponse';
import { Login2faResponse } from '../model/Login2faResponse';
import { environment } from '../../environments/environment';

export interface Sesion {
  nombre: string;
  apellidos: string;
  correo: string;
  municipio: string;
}

@Injectable({
  providedIn: 'root'
})
export class UsuarioService {

  private readonly urlUsuarios = `${environment.beusuUrl}/api/cuentas`;

  private http = inject(HttpClient);
  private router = inject(Router);

  // El usuario vive solo en memoria (nunca en sessionStorage)
  private usuarioSubject = new BehaviorSubject<Sesion | null>(null);
  public usuario$ = this.usuarioSubject.asObservable();

  // true mientras se valida el token con beusu (por ejemplo, tras pulsar F5)
  public isCheckingSession = false;

  // Token temporal del doble factor: solo en memoria (nunca en cookies ni en storage).
  // Si se recarga la página se pierde y hay que volver a iniciar sesión.
  private token2fa: string | null = null;

  constructor() {
    if (this.getSessionToken()) {
      this.isCheckingSession = true;
      this.autoLogin().subscribe({ error: () => { } });
    }
  }

  registrar(request: RegistroRequest) {
    return this.http.post(`${this.urlUsuarios}/registrar`, request);
  }

  // Ciudadano, fase 1: crea la cuenta (con firma) y devuelve el clientSecret del pago de 100 EUR
  registrarCiudadano(request: {
    nombre: string; apellidos: string; correo: string;
    password: string; confirmacionPassword: string; firma: string;
  }) {
    return this.http.post<{ clientSecret: string }>(`${this.urlUsuarios}/registrarCiudadano`, request);
  }

  // Ciudadano, fase 2: beusu comprueba con Stripe que se pago y envia el correo
  confirmarPagoRegistro(request: { correo: string; clientSecret: string }) {
    return this.http.post(`${this.urlUsuarios}/confirmarPagoRegistro`, request);
  }

  // Firma dibujada al registrarse (el ciudadano la ve en cada login)
  obtenerFirma() {
    return this.http.get<{ firma: string }>(`${this.urlUsuarios}/firma`, {
      params: { sessionToken: this.getSessionToken() ?? '' }
    });
  }

  solicitarNuevaPassword(correo: string) {
    return this.http.post(`${this.urlUsuarios}/solicitarNuevaPassword`, { correo });
  }

  crearNuevaPassword(token: string, password: string, confirmacionPassword: string) {
    return this.http.post(`${this.urlUsuarios}/nuevaPassword`, { token, password, confirmacionPassword });
  }

  // Paso 1 del login: correo y contraseña. Todavía NO da la sesión, sino un token temporal de 2FA
  login(request: LoginRequest): Observable<Login2faResponse> {
    return this.http.post<Login2faResponse>(`${this.urlUsuarios}/login`, request).pipe(
      tap(respuesta => this.token2fa = respuesta.token2fa)
    );
  }

  // true si hay un login a medias (correo y contraseña correctos, falta el código)
  hayLogin2faPendiente(): boolean {
    return this.token2fa !== null;
  }

  // Paso 2a (solo la primera vez): URL otpauth:// para pintar el QR de Google Authenticator
  activar2FA() {
    return this.http.post<{ url: string }>(`${this.urlUsuarios}/activar2FA`, { token2fa: this.token2fa });
  }

  // Paso 2b: código de 6 dígitos de Google Authenticator. Si es correcto, beusu da la sesión
  verificarCodigo(codigo: string): Observable<LoginResponse> {
    return this.http.post<LoginResponse>(`${this.urlUsuarios}/verificarCodigo`,
      { token2fa: this.token2fa, codigo }).pipe(
      tap(respuesta => {
        this.token2fa = null;
        this.setCookie('sessionToken', respuesta.token);
        this.setCookie('nombre', respuesta.nombre);
      }),
      switchMap(respuesta => this.autoLogin().pipe(map(() => respuesta)))
    );
  }

  // El token temporal ya no vale (caducado o intentos agotados): hay que volver a iniciar sesión
  olvidarLogin2fa() {
    this.token2fa = null;
  }

  autoLogin(): Observable<Sesion> {
    const token = this.getSessionToken() ?? '';
    return this.http.get<Sesion>(`${this.urlUsuarios}/validateSession`, {
      params: { sessionToken: token }
    }).pipe(
      tap({
        next: usuario => {
          this.isCheckingSession = false;
          this.usuarioSubject.next(usuario);
        },
        error: () => {
          this.isCheckingSession = false;
          this.limpiarSesion();
        }
      })
    );
  }

  logout() {
    const token = this.getSessionToken();
    const terminar = () => {
      this.limpiarSesion();
      this.router.navigate(['/login']);
    };

    if (!token) {
      terminar();
      return;
    }

    this.http.post(`${this.urlUsuarios}/logout`, null, {
      params: { sessionToken: token }
    }).subscribe({ next: terminar, error: terminar });
  }

  getUsuarioActual(): Sesion | null {
    return this.usuarioSubject.value;
  }

  getSessionToken(): string | null {
    return this.getCookie('sessionToken');
  }

  private limpiarSesion() {
    this.deleteCookie('sessionToken');
    this.deleteCookie('nombre');
    this.usuarioSubject.next(null);
  }

  private getCookie(nombre: string): string | null {
    const coincidencia = document.cookie.match(new RegExp('(?:^|; )' + nombre + '=([^;]*)'));
    return coincidencia ? decodeURIComponent(coincidencia[1]) : null;
  }

  private setCookie(nombre: string, valor: string, dias = 1) {
    document.cookie = `${nombre}=${encodeURIComponent(valor)}; path=/; max-age=${dias * 86400}; SameSite=Lax`;
  }

  private deleteCookie(nombre: string) {
    document.cookie = `${nombre}=; path=/; max-age=0`;
  }
}