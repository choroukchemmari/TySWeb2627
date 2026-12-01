import { Component, inject } from '@angular/core';
import { AsyncPipe } from '@angular/common';
import { UsuarioService } from '../services/usuario.service';

@Component({
  selector: 'app-menu',
  standalone: true,
  imports: [AsyncPipe],
  templateUrl: './menu.component.html'
})
export class MenuComponent {

  private usuarioService = inject(UsuarioService);

  usuario$ = this.usuarioService.usuario$;
  selectedOption = 0;

  select(option: number) {
    this.selectedOption = option;
  }

  cerrarSesion() {
    this.usuarioService.logout();
  }
}