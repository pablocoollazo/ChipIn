import { useCallback, useLayoutEffect, useRef, useState, type ReactNode } from 'react'

type Validadores<C extends string> = Record<C, (valor: string) => string | undefined>

/**
 * Estado de un formulario pequeño: valores, errores por campo y foco en el primero que falla.
 * - Valida al salir de un campo (si tiene algo escrito) y, mientras un campo tiene error, en cada tecla,
 *   para que el mensaje desaparezca en cuanto se arregla.
 * - Los errores del servidor (401, 409, 400) se borran al tocar cualquier campo: tras un 401 el fallo
 *   puede estar en el email aunque se muestre bajo la contraseña.
 * - El foco se mueve después de pintar el error (useLayoutEffect), para que el lector de pantalla lea el
 *   campo ya con su mensaje; `anuncio` alimenta una región aria-live para cuando el foco no se mueve.
 */
export const useFormulario = <C extends string>(iniciales: Record<C, string>, validadores: Validadores<C>) => {
  const campos = Object.keys(iniciales) as C[]
  const [valores, setValores] = useState(iniciales)
  const [errores, setErrores] = useState<Partial<Record<C, ReactNode>>>({})
  const [delServidor, setDelServidor] = useState(false)
  const [anuncio, setAnuncio] = useState({ texto: '', vez: 0 })
  const refs = useRef<Partial<Record<C, HTMLInputElement | HTMLTextAreaElement | null>>>({})
  const enfocar = useRef<C | null>(null)

  useLayoutEffect(() => {
    if (enfocar.current) refs.current[enfocar.current]?.focus()
    enfocar.current = null
  }, [errores])

  const mostrar = (nuevos: Partial<Record<C, ReactNode>>, resumen: string) => {
    setErrores(nuevos)
    enfocar.current = campos.find((c) => nuevos[c]) ?? null
    setAnuncio((a) => ({ texto: resumen, vez: a.vez + 1 }))
  }

  const props = (campo: C) => ({
    ref: (el: HTMLInputElement | HTMLTextAreaElement | null) => {
      refs.current[campo] = el
    },
    name: campo,
    value: valores[campo],
    error: errores[campo],
    onChange: (e: React.ChangeEvent<HTMLInputElement | HTMLTextAreaElement>) => {
      const valor = e.target.value
      setValores((v) => ({ ...v, [campo]: valor }))
      if (delServidor) {
        setDelServidor(false)
        setErrores({})
      } else if (errores[campo]) {
        setErrores((er) => ({ ...er, [campo]: validadores[campo](valor) }))
      }
    },
    onBlur: () => {
      if (valores[campo] !== '' && !delServidor) {
        setErrores((er) => ({ ...er, [campo]: validadores[campo](valores[campo]) }))
      }
    },
  })

  /** Valida todo; si algo falla, muestra los errores, enfoca el primero y devuelve false. */
  const validar = () => {
    const nuevos = Object.fromEntries(campos.map((c) => [c, validadores[c](valores[c])])) as Partial<Record<C, string>>
    const fallos = campos.filter((c) => nuevos[c])
    setDelServidor(false)
    if (fallos.length === 0) {
      setErrores({})
      return true
    }
    mostrar(nuevos, fallos.length === 1 ? (nuevos[fallos[0]] ?? '') : `Hay ${fallos.length} campos por revisar.`)
    return false
  }

  /** Errores que vienen del servidor (401, 409, 400 por campo), con el texto que se anuncia. */
  const marcar = (errores: Partial<Record<C, ReactNode>>, resumen: string) => {
    setDelServidor(true)
    mostrar(errores, resumen)
  }

  /** Anuncia un mensaje sin errores de campo (p. ej. "Tu cuenta está creada"). */
  const anunciar = useCallback((texto: string) => setAnuncio((a) => ({ texto, vez: a.vez + 1 })), [])

  /** Vuelve a los valores iniciales, sin errores (tras enviar un formulario que se queda en pantalla). */
  const reiniciar = () => {
    setValores(iniciales)
    setErrores({})
    setDelServidor(false)
  }

  return { valores, props, validar, marcar, anunciar, anuncio, reiniciar }
}
