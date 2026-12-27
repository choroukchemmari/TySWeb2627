import { Given } from '@cucumber/cucumber';
import assert from 'node:assert/strict';
import { CustomWorld } from '../support/world';
import { FEUS_URL, leerCuentaPrueba } from '../support/config';
import { codigoTotp } from '../support/totp';

// Paso reutilizable: login completo en feus (correo y contraseña + código de Google Authenticator,
// que se calcula a partir del secreto de la cuenta de pruebas)
Given('que el ciudadano de pruebas ha iniciado sesión con el doble factor', async function (this: CustomWorld) {
  const cuenta = leerCuentaPrueba();
  const page = this.page;

  await page.goto(`${FEUS_URL}/login`);
  await page.locator('#email').fill(cuenta.correo);
  await page.locator('#pwd').fill(cuenta.password);
  await page.getByRole('button', { name: 'Entrar' }).click();

  // La cuenta ya tiene el doble factor activado: se pide directamente el código
  await page.waitForURL('**/verificar-codigo');
  await page.locator('#codigo').fill(codigoTotp(cuenta.secreto));
  await page.getByRole('button', { name: 'Verificar' }).click();

  await page.waitForURL('**/menu');
  assert.ok(await this.sessionToken(), 'Tras el login debería haberse creado la cookie sessionToken');
});
