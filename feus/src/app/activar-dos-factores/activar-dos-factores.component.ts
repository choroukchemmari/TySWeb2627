import { Component, OnInit, inject } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { QRCodeModule } from 'angularx-qrcode';
import { UsuarioService } from '../services/usuario.service';

/**
 * Activar el doble factor (primera vez): pide a beusu la URL otpauth:// y la pinta
 * como QR para escanearla con Google Authenticator. La URL no se muestra como texto.
 */
@Component({
  selector: 'app-activar-dos-factores',
  standalone: true,
  imports: [QRCodeModule, RouterLink],
  templateUrl: './activar-dos-factores.component.html'
})
export class ActivarDosFactoresComponent implements OnInit {

  private usuarioService = inject(UsuarioService);
  private router = inject(Router);

  url = '';
  cargando = true;
  mensajeError = '';

  ngOnInit() {
    // Sin login a medias (por ejemplo, tras recargar la página) hay que empezar de nuevo
    if (!this.usuarioService.hayLogin2faPendiente()) {
      this.router.navigate(['/login']);
      return;
    }

    this.usuarioService.activar2FA().subscribe({
      next: respuesta => {
        this.cargando = false;
        this.url = respuesta.url;
      },
      error: (error: HttpErrorResponse) => {
        this.cargando = false;
        if (error.status === 409) {
          // Ya estaba activado: solo hace falta el código
          this.router.navigate(['/verificar-codigo']);
        } else if (error.status === 401) {
          this.usuarioService.olvidarLogin2fa();
          this.mensajeError = 'Ha pasado demasiado tiempo. Vuelve a iniciar sesión.';
        } else {
          this.mensajeError = 'No se ha podido preparar el doble factor. Inténtalo de nuevo.';
        }
      }
    });
  }

  continuar() {
    this.router.navigate(['/verificar-codigo']);
  }
}
