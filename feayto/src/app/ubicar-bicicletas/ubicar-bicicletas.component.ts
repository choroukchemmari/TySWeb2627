import { Component, inject, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { BicicletaMia, BicicletasService } from '../services/bicicletas.service';
import { EstacionesService, EstacionLista } from '../services/estaciones.service';

@Component({
  selector: 'app-ubicar-bicicletas',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './ubicar-bicicletas.component.html'
})
export class UbicarBicicletasComponent implements OnInit {

  private bicicletasService = inject(BicicletasService);
  private estacionesService = inject(EstacionesService);

  estaciones: EstacionLista[] = [];
  bicicletas: BicicletaMia[] = [];
  estacionId = '';
  seleccionadas = new Set<number>();
  mensaje = '';
  esError = false;

  ngOnInit() {
    this.cargar();
  }

  cargar() {
    this.estacionesService.listar().subscribe({
      next: lista => this.estaciones = lista,
      error: error => this.fallo(error)
    });
    this.bicicletasService.misBicicletas().subscribe({
      // Las alquiladas las tiene un ciudadano: no se pueden ubicar
      next: lista => this.bicicletas = lista.filter(b => b.estado !== 'ALQUILADA'),
      error: error => this.fallo(error)
    });
  }

  nombreEstacion(id: string | null): string {
    if (!id)
      return 'Sin ubicar';
    return this.estaciones.find(e => e.id === id)?.direccion ?? 'Otra estación';
  }

  marcar(id: number, marcada: boolean) {
    if (marcada)
      this.seleccionadas.add(id);
    else
      this.seleccionadas.delete(id);
  }

  ubicar() {
    this.mensaje = '';
    this.bicicletasService.ubicar(this.estacionId, Array.from(this.seleccionadas)).subscribe({
      next: () => {
        this.mostrar(`${this.seleccionadas.size} bicicleta(s) ubicada(s) en la estación`, false);
        this.seleccionadas.clear();
        this.cargar();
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