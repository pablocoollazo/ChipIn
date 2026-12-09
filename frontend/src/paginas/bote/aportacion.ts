import type { AportacionDTO, AportacionDTOEstado, MiembroDTO } from '../../api/generated/model'

// Utilidades de las aportaciones del detalle del bote.

/**
 * Cómo se paga. La API solo distingue MANUAL (Bizum o efectivo) de AUTOMATICO (tarjeta con Stripe), así que la
 * forma de pago va al principio del comentario: "Bizum" o "Bizum · nota". Un comentario con otro formato (los datos
 * de prueba, por ejemplo) se enseña entero como nota.
 */
export const FORMAS = ['Bizum', 'Efectivo', 'Tarjeta'] as const
export type Forma = (typeof FORMAS)[number]

const SEPARADOR = ' · '
/** Lo que queda para la nota: comentario tiene como mucho 255 caracteres. */
export const MAXIMO_NOTA = 255 - 'Efectivo'.length - SEPARADOR.length

export const escribirComentario = (forma: Forma, nota: string) => (nota.trim() ? `${forma}${SEPARADOR}${nota.trim()}` : forma)

export const leerComentario = (comentario?: string): { forma?: Forma; nota?: string } => {
  const m = comentario?.match(/^(Bizum|Efectivo|Tarjeta)(?: · ([\s\S]*))?$/)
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

/** Con tarjeta y sin pagar todavía: no se marca ni se confirma a mano, la confirma Stripe al pagarse. */
export const esperandoTarjeta = (a: AportacionDTO) => a.metodo === 'AUTOMATICO' && a.estado === 'PENDIENTE'

export const sinResolver = (a: AportacionDTO) => a.estado === 'PENDIENTE' || a.estado === 'MARCADA_PAGADA'

/** Orden de llegada al tarro: por fecha de confirmación. */
export const porConfirmacion = (a: AportacionDTO, b: AportacionDTO) =>
  (a.fechaConfirmacion ?? '').localeCompare(b.fechaConfirmacion ?? '')

