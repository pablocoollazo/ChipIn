import { useEffect, useRef, useState } from 'react'
import { ApiError } from '../../api/cliente'
import { erroresDeCampo, mensajeGeneral } from '../../api/errores'
import { usePostGruposIdAportaciones } from '../../api/generated/endpoints/aportaciones/aportaciones'
import { Anuncio } from '../../componentes/Anuncio'
import { Aviso } from '../../componentes/Aviso'
import { Boton } from '../../componentes/Boton'
import { Campo } from '../../componentes/Campo'
import { useFormulario } from '../../formularios/useFormulario'
import { leerImporte, maximo, validarImporte } from '../../formularios/validacion'
import { escribirComentario, FORMAS, MAXIMO_NOTA, type Forma } from './aportacion'
import { euros } from '../../formato'
import { importeEnCampo } from './partes'
import { tipoError, useRefrescarBote } from './useBote'

// Apuntar mi aportación (POST /grupos/{id}/aportaciones). Cada intento lleva su Idempotency-Key: si la red
// falla y se vuelve a pulsar con los mismos datos, se reenvía la misma clave y la API devuelve la que ya
// creó en vez de duplicarla. Con datos distintos, o después de apuntarla, la clave es nueva.

// Si hay reparto, el importe empieza con lo que le queda por poner a cada uno (su parte menos lo ya apuntado).

// Con tarjeta, la API crea el pago en Stripe y devuelve urlPago: se lleva al usuario a esa página para pagar, y al
// terminar Stripe lo devuelve al bote (?pago=ok o ?pago=cancelado, ver Bote.tsx).

export const NuevaAportacion = ({
  grupoId,
  organizador,
  sugerido,
}: {
  grupoId: number
  organizador: string | null
  sugerido?: number
}) => {
  const crear = usePostGruposIdAportaciones()
  const refrescar = useRefrescarBote(grupoId)
  const [forma, setForma] = useState<Forma>('Bizum')
  const [general, setGeneral] = useState<string | null>(null)
  const [apuntada, setApuntada] = useState(false)
  // El aviso de "Apuntada." se quita solo a los 8 s, para que no se quede después de marcarla como pagada
  useEffect(() => {
    if (!apuntada) return
    const t = setTimeout(() => setApuntada(false), 8000)
    return () => clearTimeout(t)
  }, [apuntada])
  const intento = useRef<{ clave: string; datos: string } | null>(null)
  const { valores, props, validar, marcar, anunciar, anuncio, reiniciar } = useFormulario(
    { importe: sugerido ? importeEnCampo(sugerido) : '', nota: '' },
    { importe: validarImporte('Escribe cuánto vas a poner.'), nota: (v) => maximo(v.trim(), MAXIMO_NOTA) },
  )

  const enviar = (e: React.FormEvent) => {
    e.preventDefault()
    if (crear.isPending) return
    setGeneral(null)
    setApuntada(false)
    if (!validar()) return
    const metodo = forma === 'Tarjeta' ? ('AUTOMATICO' as const) : ('MANUAL' as const)
    const data = { importe: leerImporte(valores.importe), metodo, comentario: escribirComentario(forma, valores.nota) }
    const datos = JSON.stringify(data)
    if (intento.current?.datos !== datos) intento.current = { clave: crypto.randomUUID(), datos }

    crear.mutate(
      { id: grupoId, data, headers: { 'Idempotency-Key': intento.current.clave } },
      {
        onSuccess: (aportacion) => {
          if (aportacion.urlPago) return window.location.assign(aportacion.urlPago)
          intento.current = null
          reiniciar()
          setApuntada(true)
          anunciar('Aportación apuntada. Cuando la pagues, márcala como pagada.')
          refrescar()
        },
        onError: (error) => {
          if (error instanceof ApiError && error.status === 409 && tipoError(error.body) === 'grupo-no-abierto') {
            refrescar()
            return setGeneral('El bote ya no está abierto: no admite aportaciones nuevas.')
          }
          if (error instanceof ApiError && error.status === 403) return setGeneral('Ya no estás en este bote.')
          const c = erroresDeCampo(error)
          if (c.importe) return marcar({ importe: c.importe }, c.importe)
          setGeneral(mensajeGeneral(error))
        },
      },
    )
  }

  return (
    <section id="aportar" aria-labelledby="titulo-aportar" className="scroll-mt-20 rounded-2xl border border-linea bg-superficie p-5 sm:p-6">
      <h2 id="titulo-aportar" className="font-titulo text-[1.5rem] leading-tight font-bold">
        Apuntar mi aportación
      </h2>
      <p className="mt-1.5 text-[0.9375rem] text-tinta-suave">
        {organizador === null
          ? 'Lo organizas tú: luego la confirmas.'
          : `Paga a ${organizador || 'quien organiza'} por Bizum o en mano y márcala como pagada, o paga con tarjeta y se confirma sola.`}
      </p>

      <form onSubmit={enviar} noValidate className="mt-5 flex flex-col gap-4">
        <div className="grid gap-4 sm:grid-cols-[minmax(0,1fr)_minmax(0,1.1fr)]">
          <Campo
            etiqueta="Cuánto pones"
            inputMode="decimal"
            autoComplete="off"
            sufijo="€"
            ayuda={sugerido === undefined ? undefined : sugerido > 0 ? `Te quedan ${euros(sugerido)} de tu parte.` : 'Ya has puesto tu parte.'}
            {...props('importe')}
          />
          <fieldset>
            <legend className="mb-1.5 block text-[0.9375rem] font-semibold">Cómo pagas</legend>
            <div className="grid h-13 grid-cols-3 gap-1 rounded-[10px] border-[1.5px] border-borde-campo bg-fondo p-1">
              {FORMAS.map((f) => (
                <label
                  key={f}
                  className="grid cursor-pointer place-items-center rounded-[7px] font-semibold text-tinta-suave transition-colors duration-150 has-checked:bg-tinta has-checked:text-fondo has-focus-visible:outline-[2.5px] has-focus-visible:outline-offset-2 has-focus-visible:outline-tinta"
                >
                  <input type="radio" name="forma" value={f} checked={forma === f} onChange={() => setForma(f)} className="sr-only" />
                  {f === 'Efectivo' ? 'En mano' : f}
                </label>
              ))}
            </div>
          </fieldset>
        </div>
        <Campo etiqueta="Nota (opcional)" autoComplete="off" ayuda="Por ejemplo: la mitad ahora y el resto a fin de mes." {...props('nota')} />
        {general && <Aviso tipo="error">{general}</Aviso>}
        {apuntada && (
          <Aviso tipo="info" titulo="Apuntada.">
            Cuando la pagues, márcala como pagada en la lista de aportaciones.
          </Aviso>
        )}
        <Boton
          type="submit"
          cargando={crear.isPending}
          textoCargando={forma === 'Tarjeta' ? 'Abriendo el pago…' : 'Apuntando…'}
          className="w-full sm:w-auto sm:self-start"
        >
          {forma === 'Tarjeta' ? 'Pagar con tarjeta' : 'Apuntar aportación'}
        </Boton>
        <Anuncio {...anuncio} />
      </form>
    </section>
  )
}
