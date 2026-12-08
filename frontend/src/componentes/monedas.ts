// Geometría del tarro (viewBox 320 × 440) y reparto de monedas, compartida por Tarro y quien lo use.

export const FONDO = 428
export const HOMBRO = 150
export const INTERIOR = { izq: 48, der: 272 }
export const TAPA_ARRIBA = 72

export const CUERPO = 'M86 106v18c0 16-44 22-44 52v216q0 36 36 36h164q36 0 36-36V176c0-30-44-36-44-52v-18z'

export const pasoMoneda = (r: number) => 2 * r + 4
export const monedasPorFila = (r: number) => Math.max(1, Math.floor((INTERIOR.der - INTERIOR.izq) / pasoMoneda(r)))
export const altoFila = (r: number) => r * 1.76

/** Cuántas monedas caben apiladas sin pasar del hombro del tarro. */
export const capacidad = (r: number) => {
  const filas = Math.floor((FONDO - 8 - 2 * r - (HOMBRO + 10)) / altoFila(r)) + 1
  return Math.max(1, filas) * monedasPorFila(r)
}

/**
 * Monedas sin inicial para un nivel de 0 a 1 (recaudado / objetivo), cuando no se tienen las aportaciones
 * (la lista de botes): lleno es hasta el hombro del tarro. Con algo recaudado, al menos una moneda.
 */
export const monedasParaNivel = (nivel: number, radio = 25): string[] => {
  if (!(nivel > 0)) return []
  return Array<string>(Math.max(1, Math.round(Math.min(1, nivel) * capacidad(radio)))).fill('')
}


// --- Monedas de tamaño proporcional al importe (el tarro del detalle) ---

/** Área de monedas que llena el tarro hasta el hombro: el interior (224 × 260) por lo que ocupa un montón de círculos. */
const AREA_LLENO = (INTERIOR.der - INTERIOR.izq) * (FONDO - 8 - (HOMBRO + 10)) * 0.62
export const RADIO_MIN = 11
export const RADIO_MAX = 72

/**
 * El radio de cada moneda para que su área sea proporcional a su importe: la suma de áreas de `lleno` euros llena el
 * tarro hasta el hombro. Las muy pequeñas se agrandan hasta RADIO_MIN para que se vean (y quepa la inicial).
 */
export const radiosProporcionales = (importes: number[], lleno: number) =>
  importes.map((importe) =>
    Math.min(RADIO_MAX, Math.max(RADIO_MIN, Math.sqrt(((importe / lleno) * AREA_LLENO) / Math.PI))),
  )

/**
 * Apila monedas de radios distintos como si cayeran una a una: cada una baja hasta tocar el fondo o una moneda ya
 * puesta, y se queda en el hueco más bajo (a igualdad, el más cercano al centro). Es determinista: el mismo bote se
 * dibuja siempre igual.
 */
export const apilar = (radios: number[]): { x: number; y: number; r: number }[] => {
  const puestas: { x: number; y: number; r: number }[] = []
  for (const r of radios) {
    let mejor = { x: 160, y: -Infinity }
    for (let x = INTERIOR.izq + r; x <= INTERIOR.der - r; x += 1) {
      let y = FONDO - 8 - r
      for (const p of puestas) {
        const dx = x - p.x
        const toque = r + p.r
        if (Math.abs(dx) < toque) y = Math.min(y, p.y - Math.sqrt(toque * toque - dx * dx))
      }
      if (y > mejor.y + 0.5 || (Math.abs(y - mejor.y) <= 0.5 && Math.abs(x - 160) < Math.abs(mejor.x - 160))) {
        mejor = { x, y }
      }
    }
    puestas.push({ ...mejor, r })
  }
  return puestas
}
