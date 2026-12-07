import type { ButtonHTMLAttributes } from 'react'

type Props = ButtonHTMLAttributes<HTMLButtonElement> & {
  /** Mientras se envía: el botón no responde y dice qué está pasando. */
  cargando?: boolean
  textoCargando?: string
}

/**
 * Botón principal: tomate oscuro con texto blanco en claro, tomate claro con tinta en oscuro.
 * Al pasar el ratón se oscurece en claro (aclararlo bajaría el blanco de 4,5:1) y se aclara en oscuro.
 */
export const Boton = ({ cargando, textoCargando, children, className = '', disabled, ...boton }: Props) => (
  <button
    {...boton}
    disabled={disabled || cargando}
    aria-busy={cargando || undefined}
    className={`inline-flex h-13.5 items-center justify-center rounded-[10px] bg-boton px-6 text-[1.0625rem] font-semibold text-sobre-boton shadow-[0_1px_2px_rgba(31,27,22,0.18)] transition-[filter,transform] duration-150 ease-out hover:brightness-[0.92] active:translate-y-px disabled:cursor-progress disabled:opacity-75 disabled:hover:brightness-100 dark:hover:brightness-[1.06] ${className}`}
  >
    {cargando ? (textoCargando ?? children) : children}
  </button>
)
