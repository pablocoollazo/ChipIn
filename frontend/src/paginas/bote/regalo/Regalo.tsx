import { useState } from 'react'
import { ApiError } from '../../../api/cliente'
import { mensajeGeneral } from '../../../api/errores'
import {
  useGetGruposGrupoIdRegaloAlertasPrecio,
} from '../../../api/generated/endpoints/alertas-de-precio/alertas-de-precio'
import {
  useDeleteGruposGrupoIdRegalo,
  useGetGruposGrupoIdRegalo,
  useGetGruposGrupoIdRegaloHistorialPrecios,
} from '../../../api/generated/endpoints/regalo/regalo'
import { usePatchGruposId } from '../../../api/generated/endpoints/grupos/grupos'
import type { GrupoDTO } from '../../../api/generated/model'
import { Aviso } from '../../../componentes/Aviso'
import { Boton } from '../../../componentes/Boton'
import { Confirmacion } from '../../../componentes/Confirmacion'
import { euros, fechaCorta } from '../../../formato'
import { claseEnlace } from '../../acceso/MarcoAcceso'
import { useRefrescarBote } from '../useBote'
import { nombreDesdeUrl, tiendaDesdeUrl } from './dominio'
import { FormRegalo } from './FormRegalo'
import { GraficaPrecios } from './GraficaPrecios'
import { MiAlerta } from './MiAlerta'

// El regalo del bote (opcional). Se lee en este orden: qué es, cuánto cuesta y si llega con el bote; al lado, cómo ha
// ido el precio; debajo, mi alerta. Lo enlaza y lo cambia quien organiza (enlaces discretos arriba a la derecha); los
// demás lo ven si existe. El precio lo revisa el backend cada mañana (proveedor simulado o kwery).

/** Un nombre guardado que es solo la tienda ("amazon.es") no sirve como nombre del regalo. */
const pareceDominio = (t?: string) => !t || /^[\w-]+(\.[\w-]+)+$/.test(t.trim())

const claseEnlaceSuave =
  'text-[0.9375rem] font-semibold text-tinta-suave underline decoration-linea underline-offset-4 hover:text-tinta hover:decoration-tinta'

export const Regalo = ({ bote, soyOrganizador }: { bote: GrupoDTO; soyOrganizador: boolean }) => {
  const grupoId = bote.id!
  const regalo = useGetGruposGrupoIdRegalo(grupoId)
  const hay = regalo.isSuccess
  const historial = useGetGruposGrupoIdRegaloHistorialPrecios(grupoId, { query: { enabled: hay } })
  const alertas = useGetGruposGrupoIdRegaloAlertasPrecio(grupoId, { query: { enabled: hay } })
  const quitar = useDeleteGruposGrupoIdRegalo()
  const cambiarMeta = usePatchGruposId()
  const refrescar = useRefrescarBote(grupoId)
  const [editando, setEditando] = useState(false)
  const [quitando, setQuitando] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const noHay = regalo.error instanceof ApiError && regalo.error.status === 404
  const completado = bote.estado === 'COMPLETADO'

  if (regalo.isPending) return null
  if (noHay && (!soyOrganizador || completado)) return null

  const marco = (contenido: React.ReactNode, acciones?: React.ReactNode) => (
    <section aria-labelledby="titulo-regalo" className="@container rounded-2xl border border-linea bg-superficie p-5 sm:p-6">
      <div className="flex flex-wrap items-baseline justify-between gap-x-4 gap-y-1">
        <h2 id="titulo-regalo" className="font-titulo text-[1.5rem] leading-tight font-bold">
          El regalo
        </h2>
        {acciones}
      </div>
      {contenido}
    </section>
  )

  if (regalo.isError && !noHay) return marco(<p className="mt-2 text-tinta-suave">No hemos podido cargar el regalo. {mensajeGeneral(regalo.error)}</p>)

  if (noHay) {
    return marco(
      editando ? (
        <div className="mt-4 max-w-[32rem]">
          <FormRegalo grupoId={grupoId} alTerminar={() => setEditando(false)} />
        </div>
      ) : (
        <div className="mt-2 flex flex-wrap items-center gap-x-5 gap-y-3">
          <p className="text-tinta-suave">Enlaza lo que vais a comprar y vigilamos su precio.</p>
          <Boton variante="secundario" tamano="compacto" onClick={() => setEditando(true)}>
            Enlazar regalo
          </Boton>
        </div>
      ),
    )
  }

  const r = regalo.data!
  const total = bote.totalRecaudado ?? 0
  const alerta = alertas.data?.[0]
  const nombre = (!pareceDominio(r.nombre) && r.nombre) || nombreDesdeUrl(r.url) || 'Ver el producto'
  const tienda = tiendaDesdeUrl(r.url)

  if (editando) {
    return marco(
      <div className="mt-4 max-w-[32rem]">
        <FormRegalo grupoId={grupoId} actual={r} alTerminar={() => setEditando(false)} />
      </div>,
    )
  }

  const acciones = soyOrganizador && !completado && !quitando && (
    <div className="flex gap-4">
      <button type="button" className={claseEnlaceSuave} onClick={() => setEditando(true)}>
        Cambiar
      </button>
      <button type="button" className={claseEnlaceSuave} onClick={() => setQuitando(true)}>
        Quitar
      </button>
    </div>
  )

  return marco(
    <>
      {quitando && (
        <div className="mt-4">
          <Confirmacion
            pregunta="¿Quitar el regalo?"
            textoSi="Sí, quitarlo"
            textoCargando="Quitando…"
            cargando={quitar.isPending}
            onNo={() => setQuitando(false)}
            onSi={() =>
              quitar.mutate(
                { grupoId },
                {
                  onSuccess: () => {
                    setQuitando(false)
                    refrescar()
                  },
                  onError: (e) => {
                    setQuitando(false)
                    setError(mensajeGeneral(e))
                  },
                },
              )
            }
          >
            Se borra su historial de precios y las alertas.
          </Confirmacion>
        </div>
      )}
      {error && (
        <div className="mt-3">
          <Aviso tipo="error">{error}</Aviso>
        </div>
      )}

      <div className="mt-3 grid gap-6 @min-[38rem]:grid-cols-[minmax(0,1fr)_minmax(0,1.3fr)] @min-[38rem]:gap-8">
        <div className="min-w-0">
          <a
            href={r.url}
            target="_blank"
            rel="noopener noreferrer"
            className="group block rounded-md focus-visible:outline-[2.5px] focus-visible:outline-offset-4 focus-visible:outline-tinta"
          >
            <span className="line-clamp-3 font-titulo text-[1.25rem] leading-snug font-bold [overflow-wrap:anywhere] group-hover:underline group-hover:decoration-tomate group-hover:decoration-2 group-hover:underline-offset-4">
              {nombre}
            </span>
            <span className={`${claseEnlace} mt-1 inline-block text-[0.9375rem]`}>
              Ver en {tienda}
              <span className="sr-only"> (se abre en otra pestaña)</span>
            </span>
          </a>

          {r.precioActual !== undefined ? (
            <>
              <p className="mt-5 cifra text-[2.5rem] leading-none font-extrabold tracking-[-0.02em]">{euros(r.precioActual)}</p>
              {r.fechaUltimaActualizacion && (
                <p className="mt-1 text-[0.875rem] text-tinta-suave">Precio del {fechaCorta(new Date(r.fechaUltimaActualizacion))}</p>
              )}
              <p className="mt-3 inline-flex rounded-full bg-fondo px-3 py-1 text-[0.9375rem] font-semibold">
                {total >= r.precioActual ? (
                  'Ya llega con lo del bote'
                ) : (
                  <span>
                    Faltan <span className="cifra">{euros(r.precioActual - total)}</span> para comprarlo
                  </span>
                )}
              </p>
              {/* Si se puso una meta al crear el bote, manda ella y no el precio del regalo. Quien organiza puede
                  quitarla (PATCH remove /importeObjetivo) y entonces la meta pasa a ser el precio del regalo */}
              {soyOrganizador && !completado && bote.importeObjetivo !== undefined && bote.importeObjetivo !== r.precioActual && (
                <p className="mt-3 text-[0.9375rem] text-tinta-suave">
                  La meta del bote es <span className="cifra">{euros(bote.importeObjetivo)}</span>, no el precio del regalo.{' '}
                  <button
                    type="button"
                    className={claseEnlaceSuave}
                    disabled={cambiarMeta.isPending}
                    onClick={() =>
                      cambiarMeta.mutate(
                        { id: grupoId, data: [{ op: 'remove', path: '/importeObjetivo' }] },
                        { onSuccess: () => refrescar(), onError: (e) => setError(mensajeGeneral(e)) },
                      )
                    }
                  >
                    {cambiarMeta.isPending ? 'Cambiando…' : 'Usar el precio del regalo'}
                  </button>
                </p>
              )}
            </>
          ) : (
            <p className="mt-4 text-tinta-suave">Aún sin precio: lo miramos cada mañana.</p>
          )}

          <div className="mt-6">
            <MiAlerta key={alerta?.id ?? 'nueva'} grupoId={grupoId} alerta={alerta} />
          </div>
        </div>

        {(r.imagenUrl || (historial.data && historial.data.length > 0)) && (
          <div className="min-w-0 space-y-5">
            {/* La foto del producto, tal como la da la tienda (fondo blanco casi siempre: va sobre blanco también en
                oscuro). Si no carga, desaparece en vez de dejar un icono roto. */}
            {r.imagenUrl && (
              <div className="grid place-items-center rounded-xl bg-white p-4">
                <img
                  src={r.imagenUrl}
                  alt=""
                  loading="lazy"
                  referrerPolicy="no-referrer"
                  className="max-h-56 w-auto object-contain"
                  onError={(e) => (e.currentTarget.parentElement!.hidden = true)}
                />
              </div>
            )}
            {historial.data && historial.data.length > 0 && (
              <GraficaPrecios historial={historial.data} umbral={alerta && !alerta.fechaDisparo ? alerta.precioUmbral : undefined} />
            )}
          </div>
        )}
      </div>
    </>,
    acciones,
  )
}
