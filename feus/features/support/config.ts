import { readFileSync, existsSync } from 'node:fs';
import { join } from 'node:path';

// Direcciones de los servidores locales (las mismas que usa feus en desarrollo)
export const FEUS_URL = 'http://localhost:4201';
export const BEUSU_URL = 'http://localhost:8083';
export const BEALQUILERES_URL = 'http://localhost:8081/api';

// Mismas coordenadas de prueba que usa la pantalla Alquilar (centro de Horcajo de los Montes)
export const UBICACION = { latitud: 39.32718886801317, longitud: -4.650003801099146 };

export interface CuentaPrueba {
  correo: string;
  password: string;
  secreto: string;
}

// Cuenta de ciudadano preparada expresamente para las pruebas (fichero NO subido a git)
export const FICHERO_CUENTA = join(__dirname, '..', 'data', 'cuenta-prueba.json');

export function leerCuentaPrueba(): CuentaPrueba {
  if (!existsSync(FICHERO_CUENTA))
    throw new Error('Falta features/data/cuenta-prueba.json: ejecuta antes "npm run cucumber:preparar"');
  return JSON.parse(readFileSync(FICHERO_CUENTA, 'utf-8')) as CuentaPrueba;
}
