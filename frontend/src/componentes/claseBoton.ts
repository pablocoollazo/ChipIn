export type Variante = 'principal' | 'secundario'
export type Tamano = 'normal' | 'compacto'

const BASE =
  'inline-flex items-center justify-center gap-2 rounded-[10px] font-semibold whitespace-nowrap transition-[filter,transform,background-color] duration-150 ease-out active:translate-y-px'

const VARIANTES: Record<Variante, string> = {
  // Al pasar el ratón se oscurece en claro (aclararlo bajaría el blanco de 4,5:1) y se aclara en oscuro.
  principal:
    'bg-boton text-sobre-boton shadow-[0_1px_2px_rgba(31,27,22,0.18)] hover:brightness-[0.92] dark:hover:brightness-[1.06]',
  secundario:
    'border-[1.5px] border-tinta text-tinta hover:bg-[color-mix(in_srgb,var(--tinta)_7%,transparent)]',
}

const TAMANOS: Record<Tamano, string> = {
  normal: 'h-13.5 px-6 text-[1.0625rem]',
  compacto: 'h-11 px-4 text-base',
}

/** Clases de botón, también para enlaces que parecen botones (Link a /botes/nuevo, "Ir al bote"…). */
export const claseBoton = (variante: Variante = 'principal', tamano: Tamano = 'normal') =>
  `${BASE} ${VARIANTES[variante]} ${TAMANOS[tamano]}`

