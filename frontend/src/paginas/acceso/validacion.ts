// Las mismas reglas que UsuarioDTO y AutenticacionDTO en el backend (@NotBlank, @Email, @Size):
// ni más ni menos, para no rechazar aquí lo que la API acepta.

const obligatorio = (valor: string, mensaje: string) => (valor.trim() === '' ? mensaje : undefined)
const maximo = (valor: string, max: number) =>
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
