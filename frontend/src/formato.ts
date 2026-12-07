// Formatos de importes y fechas, en español de España.

const conDecimales = new Intl.NumberFormat('es-ES', { style: 'currency', currency: 'EUR' })
const sinDecimales = new Intl.NumberFormat('es-ES', { style: 'currency', currency: 'EUR', maximumFractionDigits: 0 })

/** 74 €, 74,50 €: sin decimales cuando el importe es redondo. */
export const euros = (importe = 0) => (Number.isInteger(importe) ? sinDecimales : conDecimales).format(importe)

/** Una fecha "2026-12-20" como fecha local (new Date("2026-12-20") sería medianoche UTC: el día anterior en América). */
export const leerFecha = (iso: string) => {
  const [a, m, d] = iso.slice(0, 10).split('-').map(Number)
  return new Date(a, m - 1, d)
}

/** "20 dic", con el año solo si no es el actual. */
export const fechaCorta = (fecha: Date) =>
  fecha.toLocaleDateString('es-ES', {
    day: 'numeric',
    month: 'short',
    ...(fecha.getFullYear() !== new Date().getFullYear() && { year: 'numeric' }),
  })

/** Hoy a medianoche, para comparar con fechas sin hora. */
export const hoy = () => {
  const ahora = new Date()
  return new Date(ahora.getFullYear(), ahora.getMonth(), ahora.getDate())
}
