import type { GrupoDTOEstado } from '../api/generated/model'

// Estado de un bote (lo cambia a mano quien organiza, solo hacia delante: ABIERTO → CERRADO → COMPLETADO).
// No depende solo del color: el texto lo dice.

const ESTADOS: Record<GrupoDTOEstado, { texto: string; clase: string }> = {
  ABIERTO: { texto: 'Abierto', clase: 'bg-[color-mix(in_srgb,var(--tomate)_16%,transparent)] text-tinta' },
  CERRADO: { texto: 'Cerrado', clase: 'border border-borde-campo text-tinta-suave' },
  COMPLETADO: { texto: 'Completado', clase: 'bg-tinta text-fondo' },
}

export const EstadoBote = ({ estado = 'ABIERTO' }: { estado?: GrupoDTOEstado }) => (
  <span
    className={`inline-flex h-6 items-center rounded-full px-2.5 text-[0.8125rem] leading-none font-semibold ${ESTADOS[estado].clase}`}
  >
    {ESTADOS[estado].texto}
  </span>
)
