import { Component, inject, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { EstacionesService, EstacionLista, Punto } from '../services/estaciones.service';

@Component({
  selector: 'app-ubicar-estaciones',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './ubicar-estaciones.component.html'
})
export class UbicarEstacionesComponent implements OnInit {

  private servicio = inject(EstacionesService);

  texto = '';
  capacidad = 5;
  puntos: Punto[] = [];
  estaciones: EstacionLista[] = [];
  buscado = false;
  mensaje = '';
  esError = false;

  ngOnInit() {
    this.cargarEstaciones();
  }

  cargarEstaciones() {
    this.servicio.listar().subscribe({
      next: lista => this.estaciones = lista,
      error: error => this.fallo(error)
    });
  }

  buscar() {
    this.mensaje = '';
    this.servicio.buscarPuntos(this.texto).subscribe({
      next: puntos => {
        this.puntos = puntos;
        this.buscado = true;
      },
      error: error => this.fallo(error)
    });
  }

  ubicar(punto: Punto) {
    this.mensaje = '';
    this.servicio.ubicar(punto.id, this.capacidad).subscribe({
      next: () => {
        punto.tieneEstacion = true;
        this.mostrar(`Estación ubicada en ${punto.nombre} ${punto.numero ?? ''}`, false);
        this.cargarEstaciones();
      },
      error: error => this.fallo(error)
    });
  }

  private fallo(error: any) {
    this.mostrar(error?.error?.message ?? 'No se ha podido completar la operación', true);
  }

  private mostrar(mensaje: string, esError: boolean) {
    this.mensaje = mensaje;
    this.esError = esError;
  }
}