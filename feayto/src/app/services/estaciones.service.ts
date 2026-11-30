import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';

export interface Punto {
  id: string;
  nombre: string;
  numero: string | null;
  codigoPostal: string | null;
  latitud: number;
  longitud: number;
  tieneEstacion: boolean;
}

export interface EstacionLista {
  id: string;
  direccion: string;
  latitud: number;
  longitud: number;
  capacidad: number;
  ocupadas: number;
}

@Injectable({
  providedIn: 'root'
})
export class EstacionesService {

  private http = inject(HttpClient);

  buscarPuntos(texto: string) {
    return this.http.get<Punto[]>(`${environment.bealquileresUrl}/estaciones/puntos`, { params: { texto } });
  }

  listar() {
    return this.http.get<EstacionLista[]>(`${environment.bealquileresUrl}/estaciones`);
  }

  ubicar(featureId: string, capacidad: number) {
    return this.http.post<unknown>(`${environment.bealquileresUrl}/estaciones`, { featureId, capacidad });
  }
}