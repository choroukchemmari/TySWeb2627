import { Component, OnInit, inject } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Alquiler, AlquilerService, EstacionCercana } from '../services/alquiler.service';
import { environment } from '../../environments/environment';

@Component({
  selector: 'app-alquilar',
  standalone: true,
  imports: [DecimalPipe, DatePipe],
  templateUrl: './alquilar.component.html'
})
export class AlquilarComponent implements OnInit {

  private alquilerService = inject(AlquilerService);

  cargando = true;
  enviando = false;
  mensajeError = '';
  estacion: EstacionCercana | null = null;

  // Bicicleta que el ciudadano tiene alquilada ahora mismo (si tiene alguna)
  alquiler: Alquiler | null = null;

  // Coordenadas que de verdad se mandan al servidor
  ubicacion = environment.ubicacionSimulada;

  ngOnInit() {
    // Primero se mira si ya tiene una bici alquilada: entonces no se busca estación
    this.alquilerService.alquilerActual().subscribe({
      next: alquiler => {
        if (alquiler) {
          this.cargando = false;
          this.alquiler = alquiler;
        } else {
          this.pedirUbicacion();
        }
      },
      error: (error: HttpErrorResponse) => this.mostrarError(error)
    });
  }

  alquilar(vehiculoId: number) {
    this.enviando = true;
    this.mensajeError = '';

    this.alquilerService.alquilar(vehiculoId).subscribe({
      next: alquiler => {
        this.enviando = false;
        this.alquiler = alquiler;
        this.estacion = null;
      },
      error: (error: HttpErrorResponse) => {
        this.enviando = false;
        this.mostrarError(error);
      }
    });
  }

  private pedirUbicacion() {
    // Se pide la ubicación al navegador (Geolocation), pero se ignora la real
    // y se usan las coordenadas de prueba. Si el navegador no la da, también.
    if (navigator.geolocation) {
      navigator.geolocation.getCurrentPosition(
        () => this.buscarEstacion(),
        () => this.buscarEstacion(),
        { timeout: 5000 }
      );
    } else {
      this.buscarEstacion();
    }
  }

  private buscarEstacion() {
    this.cargando = true;
    this.mensajeError = '';

    this.alquilerService.estacionCercana(this.ubicacion.latitud, this.ubicacion.longitud).subscribe({
      next: estacion => {
        this.cargando = false;
        this.estacion = estacion;
      },
      error: (error: HttpErrorResponse) => this.mostrarError(error)
    });
  }

  private mostrarError(error: HttpErrorResponse) {
    this.cargando = false;
    // El servidor explica el motivo en "message" (sin trazas)
    const motivo = error.error?.message;

    if (error.status === 401) {
      this.mensajeError = 'Tu sesión ha caducado. Vuelve a iniciar sesión.';
    } else if (error.status === 402) {
      this.mensajeError = 'No consta el pago de los 100 € del registro, así que no puedes alquilar.';
    } else if (error.status === 404 && !this.estacion) {
      this.mensajeError = 'No hay ninguna estación con bicicletas libres.';
    } else if (motivo) {
      this.mensajeError = motivo;
    } else {
      this.mensajeError = 'Ha ocurrido un error. Inténtalo de nuevo.';
    }
  }
}
