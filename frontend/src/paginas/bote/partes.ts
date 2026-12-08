import type { AportacionDTO, GrupoDTO, MiembroDTO } from '../../api/generated/model'

// La parte de cada uno: el objetivo (el importe, o si no el precio del regalo) entre las personas que el organizador espera (personasPrevistas), redondeada
// hacia arriba al céntimo para que entre todos se llegue. Si el organizador le ha puesto una cuota a alguien, manda
// la cuota. Es orientativa: nadie está obligado a poner justo eso.

export const parteIgual = (bote: GrupoDTO): number | undefined =>
  bote.personasPrevistas && bote.objetivo ? Math.ceil((bote.objetivo * 100) / bote.personasPrevistas) / 100 : undefined

export const parteDe = (bote: GrupoDTO, miembro?: MiembroDTO): number | undefined =>
  miembro?.cuotaAsignada ?? parteIgual(bote)

/** Lo que le queda por poner a un miembro: su parte menos lo que ya ha apuntado (salvo lo rechazado). */
export const leQueda = (bote: GrupoDTO, miembro: MiembroDTO | undefined, aportaciones: AportacionDTO[]) => {
  const parte = parteDe(bote, miembro)
  if (parte === undefined || !miembro) return undefined
  const puesto = aportaciones
    .filter((a) => a.usuarioId === miembro.usuarioId && a.estado !== 'RECHAZADA')
    .reduce((s, a) => s + a.importe, 0)
  return Math.max(0, Math.round((parte - puesto) * 100) / 100)
}

/** "30" o "30,50", como se escribe en el campo de importe. */
export const importeEnCampo = (importe: number) =>
  Number.isInteger(importe) ? String(importe) : importe.toFixed(2).replace('.', ',')

/** Personas previstas: vacío vale (es opcional); si no, un entero de 1 a 1000 (@Positive @Max(1000) en GrupoDTO). */
export const validarPersonas = (v: string) => {
  const t = v.trim()
  if (t === '') return undefined
  if (!/^\d+$/.test(t)) return 'Escribe un número entero, por ejemplo 6.'
  const n = Number(t)
  if (n < 1) return 'Tiene que ser al menos 1.'
  if (n > 1000) return 'Como mucho 1000.'
  return undefined
}
