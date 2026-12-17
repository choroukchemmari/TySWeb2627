import { Component, OnInit, inject } from '@angular/core';
import { AsyncPipe } from '@angular/common';
import { UsuarioService } from '../services/usuario.service';
import { AlquilarComponent } from '../alquilar/alquilar.component';

@Component({
  selector: 'app-menu',
  standalone: true,
  imports: [AsyncPipe, AlquilarComponent],
  templateUrl: './menu.component.html'
})
export class MenuComponent implements OnInit {

  private usuarioService = inject(UsuarioService);

  usuario$ = this.usuarioService.usuario$;
  selectedOption = 0;

  // Firma (imagen PNG en base64) que el ciudadano dibujó al registrarse
  firma: string | null = null;

  ngOnInit() {
    // Si la cuenta no tiene firma (404) o falla la petición, simplemente no se muestra
    this.usuarioService.obtenerFirma().subscribe({
      next: respuesta => this.firma = respuesta.firma,
      error: () => this.firma = null
    });
  }

  select(option: number) {
    this.selectedOption = option;
  }

  cerrarSesion() {
    this.usuarioService.logout();
  }
}
