// Las mismas reglas que UsuarioDTO y AutenticacionDTO en el backend (@NotBlank, @Email, @Size):
// ni más ni menos, para no rechazar aquí lo que la API acepta.

const obligatorio = (valor: string, mensaje: string) => (valor.trim() === '' ? mensaje : undefined)
export const maximo = (valor: string, max: number) =>
  valor.length > max ? `Como mucho ${max} caracteres (llevas ${valor.length}).` : undefined

export const requerido = (mensaje: string) => (valor: string) => obligatorio(valor, mensaje)

export const validarNombre = (v: string) =>
  obligatorio(v, 'Escribe tu nombre: es lo que verán tus amigos.') ?? maximo(v, 100)

/** Cada fallo de formato con su propio mensaje, para decir qué arreglar y no solo que está mal. */
const formatoEmail = (v: string) => {
  const email = v.trim()
  if (/\s/.test(email)) return 'Sobra un espacio en el email.'
  const arrobas = email.split('@').length - 1
  if (arrobas === 0) return 'Le falta la @ al email.'
  if (arrobas > 1) return 'El email lleva más de una @.'
  if (email.startsWith('@')) return 'Falta lo que va antes de la @.'
  if (email.endsWith('@')) return 'Falta lo que va después de la @.'
  return undefined
}

export const validarEmail = (v: string) => obligatorio(v, 'Escribe tu email.') ?? formatoEmail(v) ?? maximo(v, 150)

export const validarPassword = (v: string) => obligatorio(v, 'Escribe la contraseña.') ?? maximo(v, 72)

/**
 * Un importe en euros tal como se escribe en España: "120", "120,50", "1.200,50" (o "120.50", por si acaso).
 * NaN si no es un número.
 */
export const leerImporte = (texto: string): number => {
  let t = texto.replace(/[\s€]/g, '')
  if (t.includes(',')) t = t.replace(/\./g, '').replace(',', '.')
  else if (/^\d{1,3}(\.\d{3})+$/.test(t)) t = t.replace(/\./g, '')
  return /^\d+(\.\d+)?$/.test(t) ? Number(t) : NaN
}

/** Importe positivo con como mucho dos decimales y ocho cifras enteras (@Positive @Digits(8, 2) en el backend). */
export const validarImporte = (vacio: string) => (texto: string) => {
  if (texto.trim() === '') return vacio
  const importe = leerImporte(texto)
  if (Number.isNaN(importe)) return 'Escribe solo la cantidad, por ejemplo 120 o 35,50.'
  if (importe <= 0) return 'Tiene que ser más de 0 €.'
  if (Math.round(importe * 100) !== importe * 100) return 'Como mucho dos decimales: los céntimos.'
  if (importe >= 1e8) return 'Es demasiado: como mucho 99.999.999 €.'
  return undefined
}
