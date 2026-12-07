import type { ReactNode } from 'react'

/**
 * Mensaje que no pertenece a un campo. El tipo no depende solo del color: el error lleva borde y texto
 * de error; la información, un fondo mostaza suave y su primera frase en negrita (`titulo`).
 */
export const Aviso = ({ tipo, titulo, children }: { tipo: 'error' | 'info'; titulo?: string; children: ReactNode }) => (
  <div
    role={tipo === 'error' ? 'alert' : undefined}
    className={`rounded-[10px] border-[1.5px] px-4 py-3 text-[0.9375rem] ${
      tipo === 'error'
        ? 'border-error bg-superficie font-medium text-error'
        : 'border-mostaza bg-[color-mix(in_srgb,var(--mostaza)_22%,var(--superficie))] text-tinta'
    }`}
  >
    {titulo && <strong className="font-semibold">{titulo} </strong>}
    {children}
  </div>
)
