import { Component, OnInit, inject } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { UsuarioService } from '../services/usuario.service';

/**
 * Verificar el código de 6 dígitos de Google Authenticator. Solo un código válido
 * crea la sesión (beusu la devuelve y se guarda en la cookie, como antes en el login).
 */
@Component({
  selector: 'app-verificar-codigo',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './verificar-codigo.component.html'
})
export class VerificarCodigoComponent implements OnInit {

  private usuarioService = inject(UsuarioService);
  private router = inject(Router);
  private fb = inject(FormBuilder);

  form = this.fb.nonNullable.group({
    codigo: ['', [Validators.required, Validators.pattern(/^\d{6}$/)]]
  });

  mensajeError = '';
  cargando = false;
  // true cuando el token temporal ya no vale y hay que volver al login
  volverAlLogin = false;

  ngOnInit() {
    // Sin login a medias (por ejemplo, tras recargar la página) hay que empezar de nuevo
    if (!this.usuarioService.hayLogin2faPendiente())
      this.router.navigate(['/login']);
  }

  verificar() {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.mensajeError = '';
    this.cargando = true;

    this.usuarioService.verificarCodigo(this.form.getRawValue().codigo).subscribe({
      next: () => {
        this.cargando = false;
        this.router.navigate(['/menu']);
      },
      error: (error: HttpErrorResponse) => {
        this.cargando = false;
        this.form.reset();
        const motivo: string = error.error?.message ?? '';

        if (error.status === 401 && motivo.startsWith('Código incorrecto')) {
          this.mensajeError = 'Código incorrecto. Escribe el que muestra ahora Google Authenticator.';
        } else if (error.status === 401) {
          // Token temporal caducado o intentos agotados
          this.usuarioService.olvidarLogin2fa();
          this.volverAlLogin = true;
          this.mensajeError = 'Has agotado los intentos o ha pasado demasiado tiempo. Vuelve a iniciar sesión.';
        } else if (error.status === 409) {
          this.router.navigate(['/activar-dos-factores']);
        } else {
          this.mensajeError = 'Ha ocurrido un error. Inténtalo de nuevo.';
        }
      }
    });
  }
}
