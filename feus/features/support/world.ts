import { After, Before, setDefaultTimeout, setWorldConstructor, World, IWorldOptions } from '@cucumber/cucumber';
import { APIResponse, Browser, BrowserContext, Page, chromium } from 'playwright';
import { BEALQUILERES_URL } from './config';

// Cada paso tiene hasta 60 s; los que esperan al simulador piden más tiempo en su propia definición
setDefaultTimeout(60_000);

export interface EstacionCercana {
  id: string;
  direccion: string;
  municipio: string;
  distanciaMetros: number;
  bicis: { id: number; matricula: string; bateria: number }[];
}

export class CustomWorld extends World {
  browser!: Browser;
  context!: BrowserContext;
  page!: Page;

  // Datos que unos pasos guardan para que los comprueben los siguientes (solo dentro del escenario)
  estacionEsperada: EstacionCercana | null = null;
  matriculaElegida: string | null = null;

  constructor(options: IWorldOptions) {
    super(options);
  }

  // Token de sesión: la web lo guarda en la COOKIE sessionToken (no en sessionStorage)
  async sessionToken(): Promise<string | null> {
    const cookies = await this.context.cookies();
    const cookie = cookies.find(c => c.name === 'sessionToken');
    return cookie ? decodeURIComponent(cookie.value) : null;
  }

  // Petición GET a bealquileres con la sesión del ciudadano (como hace token.interceptor.ts en feus)
  async getBealquileres(ruta: string): Promise<APIResponse> {
    const token = await this.sessionToken();
    if (!token)
      throw new Error('No hay cookie sessionToken: el ciudadano no ha iniciado sesión');
    return this.context.request.get(`${BEALQUILERES_URL}${ruta}`, {
      headers: { 'X-Session-Token': token }
    });
  }
}

setWorldConstructor(CustomWorld);

// Antes de cada escenario: un navegador nuevo y limpio (sin cookies de otros escenarios)
Before(async function (this: CustomWorld) {
  this.browser = await chromium.launch({ headless: false, slowMo: 400 });
  this.context = await this.browser.newContext();
  this.page = await this.context.newPage();
});

// Después de cada escenario: se cierra todo
After(async function (this: CustomWorld) {
  await this.context?.close();
  await this.browser?.close();
});
