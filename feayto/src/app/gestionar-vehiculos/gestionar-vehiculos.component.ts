import { Component, inject, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DecimalPipe } from '@angular/common';
import { BicicletaMia, BicicletasService } from '../services/bicicletas.service';

interface Fila extends BicicletaMia {
  estadoEdit: string;
  obsEdit: string;
}

@Component({
  selector: 'app-gestionar-vehiculos',
  standalone: true,
  imports: [FormsModule, DecimalPipe],
  templateUrl: './gestionar-vehiculos.component.html'
})
export class GestionarVehiculosComponent implements OnInit {

  private servicio = inject(BicicletasService);

  estados = ['DISPONIBLE', 'PINCHADA', 'AVERIADA', 'ROBADA', 'BAJA'];
  filas: Fila[] = [];
  cargando = false;
  mensaje = '';
  esError = false;

  ngOnInit() {
    this.cargar();
  }

  cargar() {
    this.cargando = true;
    this.servicio.misBicicletas().subscribe({
      next: lista => {
        this.filas = lista.map(b => ({ ...b, estadoEdit: b.estado, obsEdit: b.observaciones ?? '' }));
        this.cargando = false;
      },
      error: error => this.fallo(error)
    });
  }

  cambiada(f: Fila): boolean {
    return f.estado !== f.estadoEdit || (f.observaciones ?? '') !== f.obsEdit;
  }

  guardar(f: Fila) {
    this.mensaje = '';
    this.servicio.cambiarEstado(f.id, f.estadoEdit, f.obsEdit).subscribe({
      next: () => {
        f.estado = f.estadoEdit;
        f.observaciones = f.obsEdit;
        f.activo = f.estado === 'DISPONIBLE';
        this.mostrar(`Bicicleta ${f.id} actualizada`, false);
      },
      error: error => this.fallo(error)
    });
  }

  private fallo(error: any) {
    this.cargando = false;
    this.mostrar(error?.error?.message ?? 'No se ha podido completar la operación', true);
  }

  private mostrar(mensaje: string, esError: boolean) {
    this.mensaje = mensaje;
    this.esError = esError;
  }
}