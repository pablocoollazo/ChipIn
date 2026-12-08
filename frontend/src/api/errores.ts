import { ApiError } from './cliente'

/**
 * Errores de validación por campo de un 400. Formato acordado para el backend: Problem Details con una
 * propiedad `errores` = { campo: mensaje } (Spring serializa las properties del ProblemDetail en la raíz).
 * Si el backend aún no la manda, devuelve {} y la pantalla muestra el aviso general.
 */
export const erroresDeCampo = (error: unknown): Record<string, string> => {
  if (!(error instanceof ApiError) || error.status !== 400) return {}
  const errores = (error.body as { errores?: unknown } | null)?.errores
  if (typeof errores !== 'object' || errores === null) return {}
  return Object.fromEntries(
    Object.entries(errores).filter((par): par is [string, string] => typeof par[1] === 'string'),
  )
}

/** Mensaje general para lo que no tiene campo: red caída, 5xx, o un 400 sin detalle por campo. */
export const mensajeGeneral = (error: unknown): string => {
  if (!(error instanceof ApiError)) return 'No hemos podido conectar. Revisa la conexión e inténtalo otra vez.'
  if (error.status >= 500) return 'Algo ha fallado de nuestro lado. Inténtalo otra vez en un momento.'
  if (error.status === 400) return 'Hay algún dato que no cuadra. Revisa el formulario.'
  return 'No ha salido bien. Inténtalo otra vez.'
}
