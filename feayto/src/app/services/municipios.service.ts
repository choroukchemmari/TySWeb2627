import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';

@Injectable({
  providedIn: 'root'
})
export class MunicipiosService {

  private http = inject(HttpClient);

  // El municipio lo decide el servidor a partir de la sesión; aquí no se envía ninguno
  cargar() {
    return this.http.post<void>(`${environment.bealquileresUrl}/municipios/load`, null);
  }
}