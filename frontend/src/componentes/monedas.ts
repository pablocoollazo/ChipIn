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

