import { Given, Then, When } from '@cucumber/cucumber';
import assert from 'node:assert/strict';
import { CustomWorld, EstacionCercana } from '../support/world';
import { UBICACION } from '../support/config';

// Lo que puede tardar el simulador en llevar una bici a su estación de destino (se pregunta cada 5 s)
const ESPERA_MAXIMA_MS = 6 * 60_000;
const CADA_MS = 5_000;

// Espera (sin tocar la BD) hasta que GET /alquileres/actual responda 204: el ciudadano no debe ninguna bici
async function esperarQueNoDebaNinguna(world: CustomWorld) {
  const limite = Date.now() + ESPERA_MAXIMA_MS;
  let avisado = false;

  while (true) {
    const respuesta = await world.getBealquileres('/alquileres/actual');
    if (respuesta.status() === 204)
      return;

    assert.equal(respuesta.status(), 200, `GET /alquileres/actual ha respondido ${respuesta.status()}`);
    if (!avisado) {
      const alquiler = await respuesta.json();
      console.log(`\n  Esperando a que el simulador deje la bicicleta ${alquiler.matricula} en ${alquiler.estacionDestino}...`);
      avisado = true;
    }

    if (Date.now() > limite)
      assert.fail('El ciudadano sigue debiendo una bicicleta: ¿está arrancado el simulador?');
    await world.page.waitForTimeout(CADA_MS);
  }
}

Given('que el ciudadano no debe ninguna bicicleta', { timeout: ESPERA_MAXIMA_MS + 60_000 },
  async function (this: CustomWorld) {
    // Si quedó una bici en curso (por ejemplo, de una ejecución interrumpida), se espera a que el simulador la deje
    await esperarQueNoDebaNinguna(this);
  });

Given('que hay al menos una bicicleta disponible en la estación más cercana', async function (this: CustomWorld) {
  const respuesta = await this.getBealquileres(
    `/alquileres/estacionCercana?latitud=${UBICACION.latitud}&longitud=${UBICACION.longitud}`);

  assert.equal(respuesta.status(), 200,
    'No hay ninguna estación con bicicletas disponibles: hace falta al menos una bici DISPONIBLE en una estación');

  this.estacionEsperada = await respuesta.json() as EstacionCercana;
  assert.ok(this.estacionEsperada.bicis.length > 0, 'La estación más cercana no tiene bicicletas');
});

// Paso reutilizable: pulsar un botón por su texto
When('pulsa el botón {string}', async function (this: CustomWorld, texto: string) {
  await this.page.getByRole('button', { name: texto, exact: true }).click();
});

Then('ve la estación más cercana con sus bicicletas', async function (this: CustomWorld) {
  const esperada = this.estacionEsperada!;

  const titulo = this.page.getByRole('heading', { name: /Estación más cercana:/ });
  await titulo.waitFor();
  assert.ok((await titulo.textContent())?.includes(esperada.direccion),
    `La pantalla debería mostrar la estación ${esperada.direccion}`);

  // Una fila por bici, cada una con su botón Alquilar
  const filas = this.page.locator('table tbody tr');
  await filas.first().waitFor();
  assert.equal(await filas.count(), esperada.bicis.length, 'Deberían verse todas las bicis de la estación');
});

When('pulsa {string} en la primera bicicleta de la lista', async function (this: CustomWorld, boton: string) {
  const fila = this.page.locator('table tbody tr').first();
  this.matriculaElegida = (await fila.locator('td').first().textContent())?.trim() ?? null;
  assert.ok(this.matriculaElegida, 'La primera fila no tiene matrícula');

  await fila.getByRole('button', { name: boton, exact: true }).click();
});

Then('se muestra {string} con la matrícula elegida', async function (this: CustomWorld, texto: string) {
  const mensaje = this.page.getByRole('heading', { name: `${texto} ${this.matriculaElegida}` });
  await mensaje.waitFor();
});

Then('el servidor confirma que el ciudadano debe esa bicicleta', async function (this: CustomWorld) {
  const respuesta = await this.getBealquileres('/alquileres/actual');
  assert.equal(respuesta.status(), 200, 'El servidor debería tener un alquiler en curso');
  const alquiler = await respuesta.json();
  assert.equal(alquiler.matricula, this.matriculaElegida, 'El alquiler en curso es de otra bicicleta');
  assert.ok(alquiler.estacionDestino, 'El alquiler debería tener estación de destino (aviso al simulador)');
});

When('el simulador lleva la bicicleta a la estación de destino', { timeout: ESPERA_MAXIMA_MS + 60_000 },
  async function (this: CustomWorld) {
    // El simulador mueve la bici y, al llegar, avisa a bealquileres (caso Dejar), que cierra el alquiler
    await esperarQueNoDebaNinguna(this);
  });

Then('el ciudadano ya no debe ninguna bicicleta', async function (this: CustomWorld) {
  const respuesta = await this.getBealquileres('/alquileres/actual');
  assert.equal(respuesta.status(), 204, 'El alquiler debería estar cerrado');
});
