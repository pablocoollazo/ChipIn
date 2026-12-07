import type { AportacionDTO, AportacionDTOEstado, MiembroDTO } from '../../api/generated/model'

// Utilidades de las aportaciones del detalle del bote.

/**
 * Cómo se paga. La API solo distingue MANUAL de AUTOMATICO (Stripe, fuera de la UI), así que la forma de pago
 * manual va al principio del comentario: "Bizum" o "Bizum · nota". Un comentario con otro formato (los datos de
 * prueba, por ejemplo) se enseña entero como nota.
 */
export const FORMAS = ['Bizum', 'Efectivo'] as const
export type Forma = (typeof FORMAS)[number]

const SEPARADOR = ' · '
/** Lo que queda para la nota: comentario tiene como mucho 255 caracteres. */
export const MAXIMO_NOTA = 255 - 'Efectivo'.length - SEPARADOR.length

export const escribirComentario = (forma: Forma, nota: string) => (nota.trim() ? `${forma}${SEPARADOR}${nota.trim()}` : forma)

export const leerComentario = (comentario?: string): { forma?: Forma; nota?: string } => {
  const m = comentario?.match(/^(Bizum|Efectivo)(?: · ([\s\S]*))?$/)
  return m ? { forma: m[1] as Forma, nota: m[2] } : { nota: comentario || undefined }
}

export const ESTADOS_APORTACION: Record<AportacionDTOEstado, { texto: string; clase: string }> = {
  PENDIENTE: { texto: 'Sin pagar', clase: 'border-[1.5px] border-dashed border-mostaza text-tinta' },
  MARCADA_PAGADA: { texto: 'Por confirmar', clase: 'bg-mostaza text-[#1f1b16]' },
  CONFIRMADA: { texto: 'Confirmada', clase: 'bg-[color-mix(in_srgb,var(--tomate)_16%,transparent)] text-tinta' },
  RECHAZADA: { texto: 'Rechazada', clase: 'border border-borde-campo text-tinta-suave' },
}

/** "JD" de John Doe; "A" de Ana. Para las monedas del tarro. */
export const iniciales = (nombre?: string) => {
  const palabras = (nombre ?? '').trim().split(/\s+/).filter(Boolean)
  return palabras.slice(0, 2).map((p) => p.charAt(0).toUpperCase()).join('') || '?'
}

export const nombresPorId = (miembros: MiembroDTO[] = []) =>
  new Map(miembros.map((m) => [m.usuarioId, m.nombre ?? '']))

export const sinResolver = (a: AportacionDTO) => a.estado === 'PENDIENTE' || a.estado === 'MARCADA_PAGADA'

/** Orden de llegada al tarro: por fecha de confirmación. */
export const porConfirmacion = (a: AportacionDTO, b: AportacionDTO) =>
  (a.fechaConfirmacion ?? '').localeCompare(b.fechaConfirmacion ?? '')

/**
 * Las monedas del tarro: tantas como marque el nivel (recaudado / objetivo, como en la lista de botes), repartidas
 * entre quienes han aportado según lo que ha puesto cada uno (restos mayores), con al menos una por persona si
 * caben. Abajo del todo, quien aportó primero. Devuelve las iniciales en el orden en que se apilan.
 */
export const monedasPorPersona = (
  aportaciones: AportacionDTO[],
  cuantas: number,
  inicial: (usuarioId?: number) => string,
): string[] => {
  const personas: { id?: number; total: number }[] = []
  for (const a of aportaciones.filter((x) => x.estado === 'CONFIRMADA').sort(porConfirmacion)) {
    const p = personas.find((x) => x.id === a.usuarioId)
    if (p) p.total += a.importe
    else personas.push({ id: a.usuarioId, total: a.importe })
  }
  const total = personas.reduce((s, p) => s + p.total, 0)
  if (cuantas <= 0 || total <= 0) return []

  // Menos monedas que personas: una para cada una de las que más han puesto.
  if (cuantas < personas.length) {
    const top = new Set([...personas].sort((a, b) => b.total - a.total).slice(0, cuantas))
    return personas.filter((p) => top.has(p)).map((p) => inicial(p.id))
  }
  const exacto = personas.map((p) => (p.total / total) * cuantas)
  const n = exacto.map((e) => Math.max(1, Math.floor(e)))
  const resto = (i: number) => exacto[i] - Math.floor(exacto[i])
  const indices = personas.map((_, i) => i)
  let suma = n.reduce((s, x) => s + x, 0)
  for (const i of [...indices].sort((a, b) => resto(b) - resto(a))) {
    if (suma >= cuantas) break
    n[i]++
    suma++
  }
  for (const i of [...indices].sort((a, b) => n[b] - n[a])) {
    if (suma <= cuantas) break
    if (n[i] > 1) {
      n[i]--
      suma--
    }
  }
  return personas.flatMap((p, i) => Array<string>(n[i]).fill(inicial(p.id)))
}
