import { Fragment, useState, type ReactNode } from 'react'
import { ApiError } from '../../api/cliente'
import { mensajeGeneral } from '../../api/errores'
import { usePatchGruposIdAportacionesAportacionId } from '../../api/generated/endpoints/aportaciones/aportaciones'
import type { AportacionDTO, AportacionDTOEstado } from '../../api/generated/model'
import { Anuncio } from '../../componentes/Anuncio'
import { Aviso } from '../../componentes/Aviso'
import { Boton } from '../../componentes/Boton'
import { Confirmacion } from '../../componentes/Confirmacion'
import { euros, fechaCorta } from '../../formato'
import { esperandoTarjeta, ESTADOS_APORTACION, leerComentario } from './aportacion'
import { tipoError, useRefrescarBote } from './useBote'

// Las aportaciones del bote. Quien aporta marca la suya como pagada (PENDIENTE → MARCADA_PAGADA); quien
// organiza confirma o rechaza las marcadas (→ CONFIRMADA / RECHAZADA, finales). Con sitio (34rem de columna,
// container query), tablas; si no, una lista. Las dos están en el DOM y solo se ve una (display: none no se lee).

type Props = {
  grupoId: number
  aportaciones: AportacionDTO[]
  nombres: Map<number | undefined, string>
  usuarioId: number
  soyOrganizador: boolean
  completado: boolean
  /** El formulario de apuntar: va después de lo que pide atención (por confirmar, las mías sin pagar). */
  formulario?: ReactNode
}

// Con tarjeta y sin pagar todavía dice "Esperando el pago": no hay nada que hacer a mano, Stripe la confirma sola
const EstadoAportacion = ({ estado = 'PENDIENTE', tarjeta = false }: { estado?: AportacionDTOEstado; tarjeta?: boolean }) => (
  <span
    className={`inline-flex h-7 items-center rounded-full px-3 text-[0.875rem] leading-none font-semibold whitespace-nowrap ${ESTADOS_APORTACION[estado].clase}`}
  >
    {tarjeta ? 'Esperando el pago' : ESTADOS_APORTACION[estado].texto}
  </span>
)

const fecha = (iso?: string) => (iso ? fechaCorta(new Date(iso)) : '')

/** Lo que pasa al cambiar el estado de una aportación, y cómo se explica si falla. */
const useCambiarEstado = (grupoId: number, anunciar: (t: string) => void) => {
  const cambiar = usePatchGruposIdAportacionesAportacionId()
  const refrescar = useRefrescarBote(grupoId)
  const [error, setError] = useState<string | null>(null)
  const [enCurso, setEnCurso] = useState<number | null>(null)

  const ejecutar = (a: AportacionDTO, estado: AportacionDTOEstado, hecho: string, despues?: () => void) => {
    setError(null)
    setEnCurso(a.id ?? null)
    cambiar.mutate(
      { id: grupoId, aportacionId: a.id!, data: [{ op: 'replace', path: '/estado', value: estado }] },
      {
        onSuccess: () => {
          anunciar(hecho)
          despues?.()
        },
        onError: (e) => {
          const mensaje =
            e instanceof ApiError && e.status === 409
              ? tipoError(e.body) === 'transicion-estado-no-valida'
                ? 'Esa aportación ya había cambiado de estado. Te enseñamos cómo está ahora.'
                : 'El bote está completado: ya no se puede cambiar ninguna aportación.'
              : e instanceof ApiError && e.status === 403
                ? 'Ese cambio no te corresponde.'
                : mensajeGeneral(e)
          setError(mensaje)
          anunciar(mensaje)
        },
        onSettled: () => {
          setEnCurso(null)
          refrescar()
        },
      },
    )
  }
  /** Confirmar todas (escritorio, muchas a la vez): una tras otra; al final, cuántas han salido. */
  const [enLote, setEnLote] = useState(false)
  const confirmarTodas = async (lista: AportacionDTO[], despues: () => void) => {
    setError(null)
    setEnLote(true)
    let bien = 0
    for (const a of lista) {
      try {
        await cambiar.mutateAsync({ id: grupoId, aportacionId: a.id!, data: [{ op: 'replace', path: '/estado', value: 'CONFIRMADA' }] })
        bien++
      } catch {
        // Se cuenta abajo: las que fallan suelen ser las que alguien ya había cambiado.
      }
    }
    setEnLote(false)
    const fallidas = lista.length - bien
    const texto =
      `${bien === 1 ? '1 aportación confirmada' : `${bien} aportaciones confirmadas`}` +
      (fallidas ? `; ${fallidas === 1 ? '1 no se ha podido confirmar' : `${fallidas} no se han podido confirmar`} (puede que ya hubieran cambiado).` : '.')
    if (fallidas) setError(texto)
    anunciar(texto)
    despues()
    refrescar()
  }

  return { ejecutar, error, enCurso, confirmarTodas, enLote }
}

/** Acciones de una fila: "Ya la he pagado" para la mía sin pagar; confirmar o rechazar para quien organiza. */
const Acciones = ({
  a,
  props,
  cambio,
  rechazando,
  setRechazando,
  enTabla = false,
}: {
  enTabla?: boolean
  a: AportacionDTO
  props: Props
  cambio: ReturnType<typeof useCambiarEstado>
  rechazando: number | null
  setRechazando: (id: number | null) => void
}) => {
  if (props.completado) return null
  const ocupada = cambio.enCurso === a.id
  if (a.estado === 'PENDIENTE' && a.usuarioId === props.usuarioId) {
    return (
      <Boton
        variante="secundario"
        tamano="compacto"
        cargando={ocupada}
        textoCargando="Marcando…"
        onClick={() => cambio.ejecutar(a, 'MARCADA_PAGADA', 'Marcada como pagada. Ahora falta que la confirmen.')}
      >
        Ya la he pagado
      </Boton>
    )
  }
  if (a.estado === 'MARCADA_PAGADA' && props.soyOrganizador) {
    if (rechazando === a.id && !enTabla) {
      return (
        <Confirmacion
          pregunta="¿Rechazar esta aportación?"
          textoSi="Sí, rechazar"
          textoCargando="Rechazando…"
          cargando={ocupada}
          onSi={() => cambio.ejecutar(a, 'RECHAZADA', 'Aportación rechazada.', () => setRechazando(null))}
          onNo={() => setRechazando(null)}
        >
          No se puede deshacer. Hazlo si el dinero no te ha llegado.
        </Confirmacion>
      )
    }
    return (
      <div className="flex flex-wrap gap-2 @min-[34rem]:flex-nowrap">
        <Boton tamano="compacto" cargando={ocupada} textoCargando="Confirmando…" onClick={() => cambio.ejecutar(a, 'CONFIRMADA', 'Aportación confirmada: ya está en el tarro.')}>
          Confirmar
        </Boton>
        <Boton
          variante="secundario"
          tamano="compacto"
          disabled={ocupada || rechazando === a.id}
          aria-expanded={rechazando === a.id}
          onClick={() => setRechazando(a.id ?? null)}
        >
          Rechazar
        </Boton>
      </div>
    )
  }
  return null
}

const Tabla = ({
  titulo,
  filas,
  conAcciones,
  celdas,
  debajo,
  sinEstado = false,
}: {
  /** Sin la columna de estado (en "Por confirmar" todas lo están). */
  sinEstado?: boolean
  titulo: string
  filas: AportacionDTO[]
  conAcciones: boolean
  celdas: (a: AportacionDTO) => ReactNode[]
  /** Algo bajo una fila, a todo el ancho (la confirmación de rechazar, que no cabe en la celda). */
  debajo?: (a: AportacionDTO) => ReactNode
}) => (
  <table className="hidden w-full border-collapse text-left @min-[34rem]:table">
    <caption className="sr-only">{titulo}</caption>
    <thead>
      <tr className="border-b border-linea text-[0.875rem] text-tinta-suave">
        <th scope="col" className="py-2 pr-4 font-semibold">Quién</th>
        <th scope="col" className="py-2 pr-4 text-right font-semibold">Importe</th>
        <th scope="col" className="py-2 pr-4 font-semibold">Cómo</th>
        {!sinEstado && <th scope="col" className="py-2 pr-4 font-semibold">Estado</th>}
        <th scope="col" className="py-2 pr-4 font-semibold">Fecha</th>
        {conAcciones && <th scope="col" className="py-2 font-semibold"><span className="sr-only">Acciones</span></th>}
      </tr>
    </thead>
    <tbody>
      {filas.map((a) => {
        const extra = debajo?.(a)
        return (
          <Fragment key={a.id}>
            <tr className={`align-middle ${extra ? '' : 'border-b border-linea'}`}>
              {celdas(a).map((c, i) => !(sinEstado && i === 3) && (
                <td key={i} className={`py-3 pr-4 ${i === 1 ? 'text-right' : ''} ${i === 5 ? 'w-0 pr-0 whitespace-nowrap' : ''}`}>
                  {c}
                </td>
              ))}
            </tr>
            {extra && (
              <tr className="border-b border-linea">
                <td colSpan={sinEstado ? 5 : 6} className="pb-4">
                  {extra}
                </td>
              </tr>
            )}
          </Fragment>
        )
      })}
    </tbody>
  </table>
)

export const Aportaciones = (props: Props) => {
  const { grupoId, aportaciones, nombres, usuarioId, soyOrganizador } = props
  const [anuncio, setAnuncio] = useState({ texto: '', vez: 0 })
  const anunciar = (texto: string) => setAnuncio((a) => ({ texto, vez: a.vez + 1 }))
  const cambio = useCambiarEstado(grupoId, anunciar)
  const [rechazando, setRechazando] = useState<number | null>(null)
  const [confirmandoTodas, setConfirmandoTodas] = useState(false)

  const porConfirmar = aportaciones.filter((a) => a.estado === 'MARCADA_PAGADA')
  const mias = aportaciones.filter((a) => a.usuarioId === usuarioId && a.estado === 'PENDIENTE' && !esperandoTarjeta(a))
  const quien = (a: AportacionDTO) => (a.usuarioId === usuarioId ? 'Tú' : nombres.get(a.usuarioId) || 'Alguien que ya no está')

  const celdas = (a: AportacionDTO, acciones: boolean): ReactNode[] => {
    const { forma, nota } = leerComentario(a.comentario)
    return [
      <span key="quien" className="font-semibold">{quien(a)}</span>,
      <span key="importe" className="cifra font-semibold">{euros(a.importe)}</span>,
      <span key="como" className="block max-w-[16rem] text-[0.9375rem]">
        {forma === 'Efectivo' ? 'En mano' : (forma ?? '')}
        {nota && <span className="block truncate text-tinta-suave" title={nota}>{nota}</span>}
      </span>,
      <EstadoAportacion key="estado" estado={a.estado} tarjeta={esperandoTarjeta(a)} />,
      <span key="fecha" className="text-[0.9375rem] whitespace-nowrap text-tinta-suave">{fecha(a.fechaMarcadoPagado ?? a.fechaCreacion)}</span>,
      ...(acciones ? [<Acciones key="acciones" enTabla a={a} props={props} cambio={cambio} rechazando={rechazando} setRechazando={setRechazando} />] : []),
    ]
  }

  const lista = (filas: AportacionDTO[], acciones: boolean) => (
    <ul className="divide-y divide-linea @min-[34rem]:hidden">
      {filas.map((a) => {
        const { forma, nota } = leerComentario(a.comentario)
        return (
          <li key={a.id} className="py-3.5">
            <div className="flex items-baseline justify-between gap-3">
              <span className="min-w-0 truncate font-semibold">{quien(a)}</span>
              <span className="cifra shrink-0 text-[1.125rem] font-bold">{euros(a.importe)}</span>
            </div>
            <div className="mt-1.5 flex flex-wrap items-center gap-x-3 gap-y-1 text-[0.875rem] text-tinta-suave">
              <EstadoAportacion estado={a.estado} tarjeta={esperandoTarjeta(a)} />
              {forma && <span>{forma === 'Efectivo' ? 'En mano' : forma}</span>}
              <span>{fecha(a.fechaMarcadoPagado ?? a.fechaCreacion)}</span>
            </div>
            {nota && <p className="mt-1.5 text-[0.9375rem] text-tinta-suave [overflow-wrap:anywhere]">{nota}</p>}
            {acciones && (
              <div className="mt-3 empty:hidden">
                <Acciones a={a} props={props} cambio={cambio} rechazando={rechazando} setRechazando={setRechazando} />
              </div>
            )}
          </li>
        )
      })}
    </ul>
  )

  return (
    <div className="space-y-10">
      {cambio.error && <Aviso tipo="error">{cambio.error}</Aviso>}
      <Anuncio {...anuncio} />

      {soyOrganizador && !props.completado && (
        <section aria-labelledby="titulo-por-confirmar">
          <h2 id="titulo-por-confirmar" className="font-titulo text-[1.5rem] leading-tight font-bold">
            Por confirmar{porConfirmar.length > 0 && <span className="text-tinta-suave"> · {porConfirmar.length}</span>}
          </h2>
          {porConfirmar.length === 0 ? (
            <p className="mt-2 text-tinta-suave">Nada por ahora.</p>
          ) : (
            <>
              <p className="mt-1.5 text-[0.9375rem] text-tinta-suave">Confírmalas cuando te llegue el dinero.</p>
              {porConfirmar.length > 1 && (
                <div className="mt-3">
                  {confirmandoTodas ? (
                    <Confirmacion
                      pregunta={`¿Confirmar las ${porConfirmar.length}?`}
                      textoSi="Sí, confirmar todas"
                      textoCargando="Confirmando…"
                      cargando={cambio.enLote}
                      onSi={() => cambio.confirmarTodas(porConfirmar, () => setConfirmandoTodas(false))}
                      onNo={() => setConfirmandoTodas(false)}
                    >
                      Hazlo si te ha llegado el dinero de todas: suman{' '}
                      <span className="cifra font-semibold">{euros(porConfirmar.reduce((s, a) => s + a.importe, 0))}</span>.
                    </Confirmacion>
                  ) : (
                    <Boton variante="secundario" tamano="compacto" onClick={() => setConfirmandoTodas(true)}>
                      Confirmar todas ({porConfirmar.length})
                    </Boton>
                  )}
                </div>
              )}
              <div className="mt-3">
                <Tabla
                  titulo="Aportaciones por confirmar"
                  filas={porConfirmar}
                  conAcciones
                  sinEstado
                  celdas={(a) => celdas(a, true)}
                  debajo={(a) =>
                    rechazando === a.id && (
                      <Confirmacion
                        pregunta="¿Rechazar esta aportación?"
                        textoSi="Sí, rechazar"
                        textoCargando="Rechazando…"
                        cargando={cambio.enCurso === a.id}
                        onSi={() => cambio.ejecutar(a, 'RECHAZADA', 'Aportación rechazada.', () => setRechazando(null))}
                        onNo={() => setRechazando(null)}
                      >
                        No se puede deshacer. Hazlo si el dinero no te ha llegado.
                      </Confirmacion>
                    )
                  }
                />
                {lista(porConfirmar, true)}
              </div>
            </>
          )}
        </section>
      )}

      {mias.length > 0 && !props.completado && (
        <section aria-labelledby="titulo-mias" className="rounded-2xl border-[1.5px] border-dashed border-mostaza p-5">
          <h2 id="titulo-mias" className="font-titulo text-[1.25rem] leading-tight font-bold">
            {mias.length === 1 ? 'Tienes una aportación sin pagar' : `Tienes ${mias.length} aportaciones sin pagar`}
          </h2>
          <p className="mt-1.5 text-[0.9375rem] text-tinta-suave">Cuando hayas hecho el Bizum o dado el dinero, márcala como pagada.</p>
          <ul className="mt-3 space-y-3">
            {mias.map((a) => (
              <li key={a.id} className="flex flex-wrap items-center justify-between gap-3">
                <span className="cifra text-[1.125rem] font-bold">{euros(a.importe)}</span>
                <Acciones a={a} props={props} cambio={cambio} rechazando={rechazando} setRechazando={setRechazando} />
              </li>
            ))}
          </ul>
        </section>
      )}

      {props.formulario}

      <section aria-labelledby="titulo-aportaciones">
        <h2 id="titulo-aportaciones" className="font-titulo text-[1.5rem] leading-tight font-bold">
          Aportaciones{aportaciones.length > 0 && <span className="text-tinta-suave"> · {aportaciones.length}</span>}
        </h2>
        {aportaciones.length === 0 ? (
          <p className="mt-2 text-tinta-suave">
            {props.formulario ? 'Aún no hay ninguna. La primera moneda puede ser la tuya.' : 'No hay ninguna.'}
          </p>
        ) : (
          <div className="mt-3">
            <Tabla titulo="Todas las aportaciones" filas={aportaciones} conAcciones={false} celdas={(a) => celdas(a, false)} />
            {lista(aportaciones, false)}
          </div>
        )}
      </section>
    </div>
  )
}
