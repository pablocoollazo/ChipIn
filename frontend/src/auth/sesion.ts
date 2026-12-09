import { useSyncExternalStore } from 'react'

// Tokens de la sesión. Se guardan en localStorage para sobrevivir a una recarga
// (DECISIONS.md descarta las cookies HttpOnly: la API no tiene estado ni CSRF).

export type Tokens = { access: string; refresh: string }

const CLAVE = 'chipin.sesion'
const oyentes = new Set<() => void>()
// Si la última sesión la cerró el usuario (logout) y no se perdió sola (caducada): ver RequiereSesion
let cerradaAPeticion = false

const leer = (): Tokens | null => {
  try {
    const crudo = localStorage.getItem(CLAVE)
    return crudo ? (JSON.parse(crudo) as Tokens) : null
  } catch {
    return null
  }
}

let actual = leer()

const avisar = () => oyentes.forEach((oyente) => oyente())

// Otra pestaña ha entrado, renovado o cerrado sesión.
window.addEventListener('storage', (e) => {
  if (e.key !== CLAVE) return
  actual = leer()
  avisar()
})

/** Id del usuario sacado del `sub` del access token. Solo para construir URLs: quien valida es el backend. */
const idDeToken = (access: string): number | null => {
  try {
    const payload = access.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')
    const sub = Number((JSON.parse(atob(payload)) as { sub?: string }).sub)
    return Number.isInteger(sub) ? sub : null
  } catch {
    return null
  }
}

export const sesion = {
  tokens: () => actual,

  guardar(tokens: Tokens) {
    actual = tokens
    cerradaAPeticion = false
    localStorage.setItem(CLAVE, JSON.stringify(tokens))
    avisar()
  },

  /**
   * Olvida los tokens en este navegador. Para revocar el refresh token en el servidor, usar `useCerrarSesion`.
   * `aPeticion`: la cierra el usuario (logout), no se ha perdido sola.
   */
  cerrar(aPeticion = false) {
    if (!actual) return
    actual = null
    cerradaAPeticion = aPeticion
    localStorage.removeItem(CLAVE)
    avisar()
  },

  cerradaAPeticion: () => cerradaAPeticion,

  suscribir(oyente: () => void) {
    oyentes.add(oyente)
    return () => oyentes.delete(oyente)
  },
}

/** Usuario con sesión iniciada, o `null`. Se vuelve a renderizar al entrar, renovar o cerrar sesión. */
export const useUsuarioId = (): number | null => {
  const tokens = useSyncExternalStore(sesion.suscribir, sesion.tokens)
  return tokens ? idDeToken(tokens.access) : null
}
