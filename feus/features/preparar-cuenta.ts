/**
 * Ayudante (se ejecuta UNA vez): deja activado el doble factor de la cuenta de ciudadano
 * preparada expresamente para las pruebas Cucumber y guarda su secreto en
 * features/data/cuenta-prueba.json (ese fichero NO se sube a git).
 *
 * Antes: registrar el ciudadano en feus y confirmar la cuenta con el enlace,
 * SIN iniciar sesión con ella en el navegador (si no, la web activaría el 2FA con el QR).
 *
 * Uso (en una terminal dentro de feus):  npm run cucumber:preparar
 *
 * Nunca muestra en pantalla el secreto, la URL del QR, el código ni los tokens.
 */
import { createInterface } from 'node:readline';
import { writeFileSync } from 'node:fs';
import { BEUSU_URL, FICHERO_CUENTA } from './support/config';
import { codigoTotp } from './support/totp';

const CUENTAS = `${BEUSU_URL}/api/cuentas`;

async function main() {
  const correo = (await preguntar('Correo del ciudadano de pruebas: ')).trim();
  const password = await preguntar('Contraseña (no se ve al escribir): ', true);

  if (!correo || !password)
    throw new Error('Hay que escribir el correo y la contraseña.');

  // 1) Login con correo y contraseña: da un token temporal de doble factor
  const login = await post('/login', { correo, password });
  if (login.status === 401) throw new Error('Correo o contraseña incorrectos.');
  if (login.status === 403) throw new Error('La cuenta no está confirmada: abre antes el enlace de la consola de beusu.');
  if (!login.ok) throw new Error(`El login ha fallado (HTTP ${login.status}).`);
  const { token2fa, fa2Activado } = await login.json() as { token2fa: string; fa2Activado: boolean };

  if (fa2Activado)
    throw new Error('Esta cuenta ya tiene el doble factor activado (con un QR escaneado): ' +
      'su secreto ya no se puede obtener. Crea otro ciudadano nuevo solo para las pruebas.');

  // 2) Activar el doble factor: la URL otpauth:// trae el secreto (no se muestra)
  const activar = await post('/activar2FA', { token2fa });
  if (!activar.ok) throw new Error(`No se ha podido activar el doble factor (HTTP ${activar.status}).`);
  const { url } = await activar.json() as { url: string };
  const secreto = new URL(url).searchParams.get('secret');
  if (!secreto) throw new Error('La respuesta de activar2FA no trae el secreto.');

  // 3) Verificar con el código calculado: así el doble factor queda activado
  const verificar = await post('/verificarCodigo', { token2fa, codigo: codigoTotp(secreto) });
  if (!verificar.ok) throw new Error(`El código calculado no ha sido aceptado (HTTP ${verificar.status}).`);
  const { token } = await verificar.json() as { token: string };

  // Se cierra la sesión que se acaba de abrir: no hace falta para nada
  await fetch(`${CUENTAS}/logout?sessionToken=${encodeURIComponent(token)}`, { method: 'POST' });

  writeFileSync(FICHERO_CUENTA, JSON.stringify({ correo, password, secreto }, null, 2) + '\n', 'utf-8');
  console.log('Listo: el doble factor está activado y la cuenta de pruebas guardada en features/data/cuenta-prueba.json');
}

function post(ruta: string, cuerpo: unknown) {
  return fetch(`${CUENTAS}${ruta}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(cuerpo)
  });
}

// Pregunta por la terminal; con oculto = true no se ve lo que se escribe
function preguntar(texto: string, oculto = false): Promise<string> {
  const rl = createInterface({ input: process.stdin, output: process.stdout, terminal: true });
  if (oculto) {
    const original = (rl as any)._writeToOutput?.bind(rl);
    (rl as any)._writeToOutput = (s: string) => {
      if (s.startsWith(texto) || s.includes('\n')) original?.(s.startsWith(texto) ? texto : '\n');
    };
  }
  return new Promise(resolve => rl.question(texto, respuesta => { rl.close(); resolve(respuesta); }));
}

main().catch((error: Error) => {
  // Solo el mensaje, sin trazas ni datos de la cuenta
  console.error('Error: ' + error.message);
  process.exitCode = 1;
});
