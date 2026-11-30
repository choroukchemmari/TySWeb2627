import { Component, inject } from '@angular/core';
import { MunicipiosService } from '../services/municipios.service';

@Component({
  selector: 'app-cargar-municipio',
  standalone: true,
  templateUrl: './cargar-municipio.component.html'
})
export class CargarMunicipioComponent {

  private servicio = inject(MunicipiosService);

  cargando = false;
  mensaje = '';
  esError = false;

  cargar() {
    this.mensaje = '';
    this.cargando = true;
    this.servicio.cargar().subscribe({
      next: () => {
        this.cargando = false;
        this.mostrar('Municipio cargado: ya puede ubicar estaciones.', false);
      },
      error: error => {
        this.cargando = false;
        this.mostrar(error?.error?.message ?? 'No se ha podido cargar el municipio', true);
      }
    });
  }

  private mostrar(mensaje: string, esError: boolean) {
    this.mensaje = mensaje;
    this.esError = esError;
  }
}