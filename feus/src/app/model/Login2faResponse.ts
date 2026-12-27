// Respuesta del login tras correo y contraseña correctos: todavía NO hay sesión.
// token2fa es un token temporal (corta duración) para activar o verificar el doble factor.
export interface Login2faResponse {
  token2fa: string
  fa2Activado: boolean
}
