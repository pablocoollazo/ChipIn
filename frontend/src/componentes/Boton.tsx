import type { ButtonHTMLAttributes } from 'react'
import { claseBoton, type Tamano, type Variante } from './claseBoton'

type Props = ButtonHTMLAttributes<HTMLButtonElement> & {
  variante?: Variante
  tamano?: Tamano
  /** Mientras se envía: el botón no responde y dice qué está pasando. */
  cargando?: boolean
  textoCargando?: string
}

/** Botón principal (tomate) o secundario (contorno de tinta). */
export const Boton = ({
  variante = 'principal',
  tamano = 'normal',
  cargando,
  textoCargando,
  children,
  className = '',
  disabled,
  ...boton
}: Props) => (
  <button
    {...boton}
    disabled={disabled || cargando}
    aria-busy={cargando || undefined}
    className={`${claseBoton(variante, tamano)} disabled:cursor-progress disabled:opacity-75 disabled:hover:brightness-100 ${className}`}
  >
    {cargando ? (textoCargando ?? children) : children}
  </button>
)
