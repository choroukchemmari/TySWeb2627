import { Component, inject } from '@angular/core';
import { AsyncPipe } from '@angular/common';
import { UsuarioService } from '../services/usuario.service';
import { MapaComponent } from '../mapa/mapa.component';
import { CrearVehiculosComponent } from '../crear-vehiculos/crear-vehiculos.component';
import { ComprarBicicletasComponent } from '../comprar-bicicletas/comprar-bicicletas.component';
import { GestionarVehiculosComponent } from '../gestionar-vehiculos/gestionar-vehiculos.component';
import { UbicarEstacionesComponent } from '../ubicar-estaciones/ubicar-estaciones.component';
import { UbicarBicicletasComponent } from '../ubicar-bicicletas/ubicar-bicicletas.component';
import { CargarMunicipioComponent } from '../cargar-municipio/cargar-municipio.component';

@Component({
  selector: 'app-menu',
  standalone: true,
  imports: [AsyncPipe, MapaComponent, CrearVehiculosComponent, ComprarBicicletasComponent,
    GestionarVehiculosComponent, UbicarEstacionesComponent, UbicarBicicletasComponent,
    CargarMunicipioComponent],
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