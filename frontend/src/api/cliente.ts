import { sesion } from '../auth/sesion'

// Mutators de orval: todas las llamadas generadas pasan por aquí (ver orval.config.ts para qué
// operación usa cada uno). Es el único sitio del frontend donde se llama a fetch.

/** Error de la API: el status y el cuerpo, normalmente un Problem Details (RFC 7807). */
export class ApiError<E = unknown> extends Error {
  readonly status: number
  readonly body: E

  constructor(status: number, body: E) {
    const detalle = (body as { detail?: unknown } | null)?.detail
    super(typeof detalle === 'string' ? detalle : `Error ${status}`)
    this.name = 'ApiError'
    this.status = status
    this.body = body
  }
}

/** Tipo de error de los hooks generados (orval lo importa de este fichero). */
export type ErrorType<E> = ApiError<E>

/** Login y refresh devuelven 204 con los tokens en las cabeceras Authorization y Refresh-Token. */
const guardarTokens = (respuesta: Response) => {
  const access = respuesta.headers.get('Authorization')?.replace(/^Bearer\s+/i, '')
  const refresh = respuesta.headers.get('Refresh-Token')
  if (access && refresh) sesion.guardar({ access, refresh })
}

const leerCuerpo = async (respuesta: Response): Promise<unknown> => {
  const texto = await respuesta.text()
  if (!texto) return undefined
  const tipo = respuesta.headers.get('Content-Type') ?? ''
  return tipo.includes('json') ? JSON.parse(texto) : texto
}

const procesar = async <T>(respuesta: Response): Promise<T> => {
  const cuerpo = await leerCuerpo(respuesta)
  if (!respuesta.ok) throw new ApiError(respuesta.status, cuerpo)
  guardarTokens(respuesta)
  return cuerpo as T
}

// Una sola renovación a la vez: si varias peticiones reciben 401 juntas, todas esperan a la misma.
// Rotar el mismo refresh token dos veces haría que el backend lo tomara por robado y cerrara todas las sesiones.
let renovacion: Promise<boolean> | null = null

/** POST /refresh-tokens. true si hay tokens nuevos; false si el servidor rechaza el refresh token. */
const renovar = (): Promise<boolean> =>
  (renovacion ??= (async () => {
    try {
      const refresh = sesion.tokens()?.refresh
      if (!refresh) return false
      // fetch directo y no el postRefreshTokens generado: este fichero es el que usa el código generado.
      const respuesta = await fetch('/refresh-tokens', { method: 'POST', headers: { 'Refresh-Token': refresh } })
      if (!respuesta.ok) return false
      guardarTokens(respuesta)
      return true
    } finally {
      renovacion = null
    }
  })())

const conToken = (init: RequestInit, access: string | undefined): RequestInit => {
  const headers = new Headers(init.headers)
  if (access) headers.set('Authorization', `Bearer ${access}`)
  return { ...init, headers }
}

/**
 * Mutator por defecto, para los endpoints protegidos. Añade el access token y, ante un 401, renueva
 * la sesión una sola vez y repite la petición. Si no se puede renovar, o la repetición vuelve a dar
 * 401, cierra la sesión.
 */
export const cliente = async <T>(url: string, init: RequestInit): Promise<T> => {
  const enviado = sesion.tokens()?.access
  let respuesta = await fetch(url, conToken(init, enviado))

  if (respuesta.status === 401) {
    // Si otra petición ya renovó mientras esta iba y venía, basta con repetirla con el token nuevo.
    const renovada = sesion.tokens()?.access !== enviado || (await renovar())
    const access = sesion.tokens()?.access
    if (renovada && access) respuesta = await fetch(url, conToken(init, access))
    if (respuesta.status === 401) sesion.cerrar()
  }

  return procesar<T>(respuesta)
}

/** Para operaciones con `security: []` (registro, login, refresh, logout): ni token ni renovación. */
export const clientePublico = async <T>(url: string, init: RequestInit): Promise<T> =>
  procesar<T>(await fetch(url, init))

/**
 * Para operaciones que piden la cabecera Idempotency-Key. Si el llamante no la da, genera una; la
 * misma clave se reutiliza si `cliente` repite la petición tras renovar la sesión. Para que un doble
 * envío del mismo formulario no cree dos aportaciones, el formulario debe generar su propia clave
 * (una por intento) y pasarla en la llamada.
 */
export const clienteIdempotente = async <T>(url: string, init: RequestInit): Promise<T> => {
  const headers = new Headers(init.headers)
  if (!headers.get('Idempotency-Key')) headers.set('Idempotency-Key', crypto.randomUUID())
  return cliente<T>(url, { ...init, headers })
}
