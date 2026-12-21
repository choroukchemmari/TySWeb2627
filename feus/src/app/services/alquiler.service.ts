import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';

export interface BiciAlquilable {
  id: number;
  matricula: string;
  bateria: number;
}

export interface Alquiler {
  id: string;
  vehiculoId: number;
  matricula: string;
  bateria: number;
  estacionOrigen: string;
  estacionDestino: string | null;
  fechaInicio: string;
}

export interface EstacionCercana {
  id: string;
  direccion: string;
  municipio: string;
  latitud: number;
  longitud: number;
  distanciaMetros: number;
  bicis: BiciAlquilable[];
}

@Injectable({
  providedIn: 'root'
})
export class AlquilerService {

  // El token de sesión lo añade token.interceptor.ts (cabecera X-Session-Token)
  private readonly url = `${environment.bealquileresUrl}/alquileres`;

  private http = inject(HttpClient);

  estacionCercana(latitud: number, longitud: number) {
    return this.http.get<EstacionCercana>(`${this.url}/estacionCercana`, {
      params: { latitud, longitud }
    });
  }

  alquilar(vehiculoId: number) {
    return this.http.post<Alquiler>(`${this.url}/alquilar`, { vehiculoId });
  }

  // Devuelve null si el ciudadano no tiene ninguna bicicleta alquilada (204)
  alquilerActual() {
    return this.http.get<Alquiler | null>(`${this.url}/actual`);
  }
}
