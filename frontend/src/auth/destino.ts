import type { Location } from 'react-router'

/**
 * Estado de navegación de /entrar y /registro. `desde` lo pone RequiereSesion al mandar aquí a quien no
 * tenía sesión; se pasa de una pantalla a otra para no perder el destino.
 */
export type EstadoAcceso = {
  desde?: Pick<Location, 'pathname' | 'search'>
  /** Email ya escrito (409 de registro → "Entrar con él", o registro hecho pero login fallido). */
  email?: string
  aviso?: 'cuenta-creada'
}

export const leerEstadoAcceso = (state: unknown): EstadoAcceso =>
  typeof state === 'object' && state !== null ? (state as EstadoAcceso) : {}

/** A dónde ir al tener sesión: donde iba, o mis botes. */
export const rutaDestino = ({ desde }: EstadoAcceso) =>
  desde && desde.pathname !== '/entrar' && desde.pathname !== '/registro'
    ? desde.pathname + desde.search
    : '/botes'

// Formato de un código de invitación: los que genera GrupoService son 8 caracteres de A-Z y 2-9, pero los de
// los datos de prueba están hechos a mano (DEMO2026 lleva un 0), así que se acepta cualquier código de 4 a 12
// letras o números (el tamaño de la columna). Lo demás no se pinta: así nadie puede poner su propio texto
// en grande bajo "Te han invitado a un bote"; /unirse ya dirá si el código existe.
export const FORMATO_CODIGO = /^[A-Z0-9]{4,12}$/

/** Un código tal como se escribe o se pega: sin espacios y en mayúsculas. */
export const normalizarCodigo = (codigo: string) => codigo.replace(/\s+/g, '').toUpperCase()

/** Código de invitación, normalizado, si el destino es /unirse?codigo=… con un código bien formado. */
export const codigoInvitacion = ({ desde }: EstadoAcceso): string | null => {
  if (desde?.pathname !== '/unirse') return null
  const codigo = normalizarCodigo(new URLSearchParams(desde.search).get('codigo') ?? '')
  return FORMATO_CODIGO.test(codigo) ? codigo : null
}
