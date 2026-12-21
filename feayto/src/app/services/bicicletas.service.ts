import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';

export interface BicicletaMia {
  id: number;
  estado: string;
  observaciones: string | null;
  estacionId: string | null;
  activo: boolean;
  bateria: number;   // % actual (con la carga acumulada en la estación)
}

@Injectable({
  providedIn: 'root'
})
export class BicicletasService {

  private http = inject(HttpClient);

  misBicicletas() {
    return this.http.get<BicicletaMia[]>(`${environment.bealquileresUrl}/vehiculos/mios`);
  }

  cambiarEstado(vehiculoId: number, estado: string, observaciones: string) {
    return this.http.post<void>(`${environment.bealquileresUrl}/vehiculos/cambiarEstado`,
      { vehiculoId, estado, observaciones });
  }

  ubicar(estacionId: string, vehiculoIds: number[]) {
    return this.http.post<void>(`${environment.bealquileresUrl}/vehiculos/ubicar`,
      { estacionId, vehiculoIds });
  }
}