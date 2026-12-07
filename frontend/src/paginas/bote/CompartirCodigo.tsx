import { useEffect, useState } from 'react'
import { Boton } from '../../componentes/Boton'

// El código de invitación, grande, para copiarlo o mandar el enlace /unirse?codigo=… (con él se entra
// directo: sin cuenta, pasa por /registro y vuelve). En el móvil, "Compartir" abre el menú del sistema
// (WhatsApp…); donde no hay, se copia el enlace.

type Hecho = 'codigo' | 'enlace' | 'error' | null

export const CompartirCodigo = ({ codigo, nombre, abierto }: { codigo: string; nombre: string; abierto: boolean }) => {
  const [hecho, setHecho] = useState<Hecho>(null)
  const enlace = `${window.location.origin}/unirse?codigo=${encodeURIComponent(codigo)}`
  const puedeCompartir = typeof navigator.share === 'function'

  useEffect(() => {
    if (!hecho) return
    const t = setTimeout(() => setHecho(null), 2500)
    return () => clearTimeout(t)
  }, [hecho])

  const copiar = async (texto: string, que: 'codigo' | 'enlace') => {
    try {
      await navigator.clipboard.writeText(texto)
      setHecho(que)
    } catch {
      setHecho('error')
    }
  }

  const compartir = async () => {
    try {
      await navigator.share({ title: nombre, text: `Únete al bote «${nombre}» en Chip In con el código ${codigo}:`, url: enlace })
    } catch (e) {
      // Cancelar el menú del sistema no es un error.
      if ((e as DOMException).name !== 'AbortError') copiar(enlace, 'enlace')
    }
  }

  return (
    <section aria-labelledby="titulo-codigo" className="rounded-2xl border border-linea bg-superficie p-5">
      <h2 id="titulo-codigo" className="text-[0.9375rem] font-semibold text-tinta-suave">
        Código para unirse
      </h2>
      <p className="mt-1 font-titulo text-[2.25rem] leading-none font-extrabold tracking-[0.04em] break-all select-all">{codigo}</p>
      {abierto ? (
        <>
          <p className="mt-3 text-[0.9375rem] text-tinta-suave">Pásalo al grupo: con el enlace entran directos.</p>
          <div className="mt-4 grid grid-cols-2 gap-2.5">
            <Boton variante="secundario" tamano="compacto" onClick={() => copiar(codigo, 'codigo')}>
              {hecho === 'codigo' ? 'Copiado' : 'Copiar código'}
            </Boton>
            <Boton tamano="compacto" onClick={() => (puedeCompartir ? compartir() : copiar(enlace, 'enlace'))}>
              {hecho === 'enlace' ? 'Enlace copiado' : puedeCompartir ? 'Compartir enlace' : 'Copiar enlace'}
            </Boton>
          </div>
          <p role="status" className="mt-2 min-h-[1.25rem] text-[0.875rem] text-tinta-suave">
            {hecho === 'codigo' && 'Código copiado.'}
            {hecho === 'enlace' && 'Enlace copiado: pégalo en el chat del grupo.'}
            {hecho === 'error' && 'No se ha podido copiar. Mantén pulsado el código para seleccionarlo.'}
          </p>
        </>
      ) : (
        <p className="mt-3 text-[0.9375rem] text-tinta-suave">El bote ya no está abierto: nadie más puede unirse.</p>
      )}
    </section>
  )
}
