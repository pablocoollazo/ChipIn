import { useEffect, useRef, type ReactNode } from 'react'
import { Boton } from './Boton'

/**
 * Confirmación en el sitio, para lo que no se puede deshacer (rechazar una aportación, cerrar un bote).
 * Sin modal: aparece donde estaba el botón y el foco pasa a "No", la opción segura.
 */
export const Confirmacion = ({
  pregunta,
  children,
  textoSi,
  textoCargando,
  cargando,
  onSi,
  onNo,
}: {
  pregunta: string
  children?: ReactNode
  textoSi: string
  textoCargando?: string
  cargando?: boolean
  onSi: () => void
  onNo: () => void
}) => {
  const no = useRef<HTMLButtonElement>(null)
  useEffect(() => no.current?.focus(), [])
  return (
    <div role="group" aria-label={pregunta} className="rounded-xl border-[1.5px] border-tinta bg-superficie p-4">
      <p className="font-semibold">{pregunta}</p>
      {children && <div className="mt-1 text-[0.9375rem] text-tinta-suave">{children}</div>}
      <div className="mt-3 flex flex-wrap gap-2">
        <Boton tamano="compacto" onClick={onSi} cargando={cargando} textoCargando={textoCargando}>
          {textoSi}
        </Boton>
        <button
          ref={no}
          type="button"
          onClick={onNo}
          disabled={cargando}
          className="h-11 rounded-[10px] px-4 font-semibold text-tinta hover:bg-[color-mix(in_srgb,var(--tinta)_7%,transparent)]"
        >
          No, dejarlo
        </button>
      </div>
    </div>
  )
}
