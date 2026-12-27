import { createHmac } from 'node:crypto';

// Código TOTP de 6 cifras (RFC 6238), el mismo que muestra Google Authenticator:
// HMAC-SHA1 del número de intervalos de 30 s desde 1970, con el secreto en base32.
export function codigoTotp(secretoBase32: string, ahora: number = Date.now()): string {
  const clave = base32ADatos(secretoBase32);
  const intervalo = Math.floor(ahora / 1000 / 30);

  const contador = Buffer.alloc(8);
  contador.writeBigUInt64BE(BigInt(intervalo));

  const hmac = createHmac('sha1', clave).update(contador).digest();
  const desplazamiento = hmac[hmac.length - 1] & 0x0f;
  const numero = (hmac.readUInt32BE(desplazamiento) & 0x7fffffff) % 1_000_000;

  return numero.toString().padStart(6, '0');
}

function base32ADatos(texto: string): Buffer {
  const alfabeto = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567';
  const limpio = texto.toUpperCase().replace(/[\s=]/g, '');
  let bits = '';
  for (const letra of limpio) {
    const valor = alfabeto.indexOf(letra);
    if (valor < 0)
      throw new Error('El secreto del doble factor no es base32 válido');
    bits += valor.toString(2).padStart(5, '0');
  }
  const bytes: number[] = [];
  for (let i = 0; i + 8 <= bits.length; i += 8)
    bytes.push(parseInt(bits.substring(i, i + 8), 2));
  return Buffer.from(bytes);
}
