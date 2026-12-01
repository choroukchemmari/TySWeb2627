import { AfterViewInit, Component, inject, OnDestroy } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { filter, take } from 'rxjs';
import * as L from 'leaflet';
import { SimuladorService } from '../services/simulador.service';
import { EstacionesService } from '../services/estaciones.service';
import { UsuarioService } from '../services/usuario.service';
import { VehiculoDto } from '../model/VehiculoDto';
import { environment } from '../../environments/environment';

@Component({
  selector: 'app-mapa',
  standalone: true,
  imports: [DecimalPipe],
  templateUrl: './mapa.component.html',
  styleUrl: './mapa.component.scss'
})
export class MapaComponent implements AfterViewInit, OnDestroy {

  private simulador = inject(SimuladorService);
  private estaciones = inject(EstacionesService);
  private usuarioService = inject(UsuarioService);

  municipio = '';
  vehiculos: VehiculoDto[] = [];
  mensaje = '';
  esError = false;
  conectado = false;

  private map!: L.Map;
  private markers = new Map<string, L.Marker>();
  private capaEstaciones = L.layerGroup();
  private rutaSeleccionada?: L.Polyline;
  private socket?: WebSocket;
  private cerradoAMano = false;

  ngAfterViewInit(): void {
    // Vista inicial: España entera, hasta saber cuál es el municipio
    this.map = L.map('map').setView([40.0, -3.7], 6);

    L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 19,
      attribution: '&copy; OpenStreetMap contributors'
    }).addTo(this.map);

    this.capaEstaciones.addTo(this.map);
    setTimeout(() => this.map.invalidateSize());

    // El municipio sale de la sesión, no de lo que elija el usuario
    this.usuarioService.usuario$.pipe(filter(u => !!u), take(1)).subscribe(usuario => {
      this.municipio = usuario!.municipio;
      this.centrarMapa();
      this.cargarEstaciones();
      this.conectar();
    });
  }

  private centrarMapa() {
    this.simulador.getCities().subscribe(ciudades => {
      const ciudad = ciudades.find(c => c.name === this.municipio);
      if (ciudad && ciudad.latitude && ciudad.longitude)
        this.map.setView([ciudad.latitude, ciudad.longitude], 15);
    });
  }

  cargarEstaciones() {
    this.estaciones.listar().subscribe({
      next: lista => {
        this.capaEstaciones.clearLayers();
        for (const e of lista) {
          L.circleMarker([e.latitud, e.longitud], { radius: 9 })
            .bindTooltip(`${e.direccion} (${e.ocupadas}/${e.capacidad} bicicletas)`)
            .addTo(this.capaEstaciones);
        }
      },
      error: error => this.mostrar(error?.error?.message ?? 'No se han podido cargar las estaciones', true)
    });
  }

  // Consultar mapa: conexión WebSocket con bealquileres (el token va en la dirección)
  private conectar() {
    const base = environment.bealquileresUrl.replace(/^http/, 'ws').replace(/\/api$/, '');
    this.socket = new WebSocket(`${base}/ws/mapa?sessionToken=${encodeURIComponent(this.leerToken())}`);

    this.socket.onopen = () => {
      this.conectado = true;
      this.mensaje = '';
    };

    this.socket.onmessage = (evento: MessageEvent) => {
      const datos = JSON.parse(evento.data);
      if (Array.isArray(datos)) {
        this.vehiculos = datos;
        this.actualizarMarcadores();
        this.mensaje = '';
      } else if (datos.error) {
        this.mostrar(datos.error, true);
      }
    };

    this.socket.onclose = () => {
      this.conectado = false;
      if (!this.cerradoAMano)
        this.mostrar('Se ha perdido la conexión con el servidor. Vuelva a entrar en esta opción.', true);
    };
  }

  private leerToken(): string {
    const cookie = document.cookie.split('; ').find(c => c.startsWith('sessionToken='));
    return cookie ? decodeURIComponent(cookie.split('=')[1]) : '';
  }

  mostrarRuta(vehiculo: VehiculoDto): void {
    this.simulador.getRuta(this.municipio, vehiculo.matricula).subscribe(puntos => {
      this.rutaSeleccionada?.remove();
      const latLngs: L.LatLngExpression[] = puntos.map(p => [p.latitude, p.longitude]);
      this.rutaSeleccionada = L.polyline(latLngs, { weight: 4, opacity: 0.8 }).addTo(this.map);
    });
  }

  private crearIcono(matricula: string): L.DivIcon {
    return L.divIcon({
      className: 'bicycle-marker',
      html: `
      <div class="bicycle-marker-content">
        <div class="bicycle-icon">🚴</div>
        <div class="bicycle-label">${matricula}</div>
      </div>
    `,
      iconSize: [60, 48],
      iconAnchor: [30, 20]
    });
  }

  private actualizarMarcadores(): void {
    const actuales = new Set<string>();

    for (const vehiculo of this.vehiculos) {
      actuales.add(vehiculo.matricula);
      const posicion: L.LatLngExpression = [vehiculo.latitudActual, vehiculo.longitudActual];
      const marcador = this.markers.get(vehiculo.matricula);
      if (marcador) {
        marcador.setLatLng(posicion);
      } else {
        const nuevo = L.marker(posicion, { icon: this.crearIcono(vehiculo.matricula) });
        nuevo.bindTooltip(vehiculo.matricula).addTo(this.map);
        this.markers.set(vehiculo.matricula, nuevo);
      }
    }

    // Quitar las bicicletas que ya no circulan
    for (const [matricula, marcador] of this.markers) {
      if (!actuales.has(matricula)) {
        marcador.remove();
        this.markers.delete(matricula);
      }
    }
  }

  // Los dos botones siguientes sirven para la demostración: generan bicicletas simuladas en SU municipio
  simulacionAleatoria() {
    this.simulador.simulacionAleatoria(this.municipio).subscribe({
      error: () => this.mostrar('No se ha podido iniciar la simulación', true)
    });
  }

  generarBicicleta(): void {
    this.simulador.generateBicycle(this.municipio).subscribe({
      next: (resultado: any) => {
        const elemento = resultado?.elements?.[0];
        if (elemento && !elemento.arrancado)
          this.mostrar(elemento.error ?? 'No se ha podido generar la bicicleta', true);
      },
      error: () => this.mostrar('No se ha podido generar la bicicleta', true)
    });
  }

  private mostrar(mensaje: string, esError: boolean) {
    this.mensaje = mensaje;
    this.esError = esError;
  }

  ngOnDestroy(): void {
    this.cerradoAMano = true;
    this.socket?.close();
    this.map?.remove();
  }
}