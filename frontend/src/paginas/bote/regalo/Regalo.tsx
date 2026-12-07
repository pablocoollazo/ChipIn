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
import type { GrupoDTO } from '../../../api/generated/model'
import { Aviso } from '../../../componentes/Aviso'
import { Boton } from '../../../componentes/Boton'
import { Confirmacion } from '../../../componentes/Confirmacion'
import { euros, fechaCorta } from '../../../formato'
import { claseEnlace } from '../../acceso/MarcoAcceso'
import { useRefrescarBote } from '../useBote'
import { dominio } from './dominio'
import { FormRegalo } from './FormRegalo'
import { GraficaPrecios } from './GraficaPrecios'
import { MiAlerta } from './MiAlerta'

// El regalo del bote (opcional): enlace, precio de hoy, cómo ha ido el precio y mi alerta. Lo enlaza y lo cambia
// quien organiza; los demás lo ven si existe. El precio lo revisa el backend cada mañana (proveedor simulado o kwery).

export const Regalo = ({ bote, soyOrganizador }: { bote: GrupoDTO; soyOrganizador: boolean }) => {
  const grupoId = bote.id!
  const regalo = useGetGruposGrupoIdRegalo(grupoId)
  const hay = regalo.isSuccess
  const historial = useGetGruposGrupoIdRegaloHistorialPrecios(grupoId, { query: { enabled: hay } })
  const alertas = useGetGruposGrupoIdRegaloAlertasPrecio(grupoId, { query: { enabled: hay } })
  const quitar = useDeleteGruposGrupoIdRegalo()
  const refrescar = useRefrescarBote(grupoId)
  const [editando, setEditando] = useState(false)
  const [quitando, setQuitando] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const noHay = regalo.error instanceof ApiError && regalo.error.status === 404
  const completado = bote.estado === 'COMPLETADO'

  if (regalo.isPending) return null
  if (noHay && (!soyOrganizador || completado)) return null

  const marco = (contenido: React.ReactNode) => (
    <section aria-labelledby="titulo-regalo" className="rounded-2xl border border-linea bg-superficie p-5">
      <h2 id="titulo-regalo" className="text-[0.9375rem] font-semibold text-tinta-suave">
        El regalo
      </h2>
      {contenido}
    </section>
  )

  if (regalo.isError && !noHay) return marco(<p className="mt-2 text-tinta-suave">No hemos podido cargar el regalo. {mensajeGeneral(regalo.error)}</p>)

  if (noHay) {
    return marco(
      editando ? (
        <div className="mt-3">
          <FormRegalo grupoId={grupoId} alTerminar={() => setEditando(false)} />
        </div>
      ) : (
        <>
          <p className="mt-1">¿Es para comprar algo? Enlázalo y seguiremos su precio para saber cuándo conviene.</p>
          <Boton variante="secundario" tamano="compacto" className="mt-3" onClick={() => setEditando(true)}>
            Enlazar un regalo
          </Boton>
        </>
      ),
    )
  }

  const r = regalo.data!
  const total = bote.totalRecaudado ?? 0
  const alerta = alertas.data?.[0]

  if (editando) {
    return marco(
      <div className="mt-3">
        <FormRegalo grupoId={grupoId} actual={r} alTerminar={() => setEditando(false)} />
      </div>,
    )
  }

  return marco(
    <>
      <p className="mt-1 font-titulo text-[1.25rem] leading-snug font-bold [overflow-wrap:anywhere]">{r.nombre || dominio(r.url)}</p>
      <a href={r.url} target="_blank" rel="noopener noreferrer" className={`${claseEnlace} text-[0.9375rem]`}>
        Verlo en {r.tienda || dominio(r.url)}
        <span className="sr-only"> (se abre en otra pestaña)</span>
      </a>

      {r.precioActual !== undefined ? (
        <>
          <p className="mt-4 flex flex-wrap items-baseline gap-x-2">
            <span className="cifra text-[2rem] leading-none font-extrabold tracking-[-0.02em]">{euros(r.precioActual)}</span>
            {r.fechaUltimaActualizacion && (
              <span className="text-[0.875rem] text-tinta-suave">precio del {fechaCorta(new Date(r.fechaUltimaActualizacion))}</span>
            )}
          </p>
          <p className="mt-1.5 text-[0.9375rem]">
            {total >= r.precioActual ? (
              'Con lo que hay en el bote ya llega para comprarlo.'
            ) : (
              <>
                Faltan <span className="cifra font-semibold">{euros(r.precioActual - total)}</span> en el bote para comprarlo hoy.
              </>
            )}
          </p>
          {historial.data && (
            <div className="mt-5">
              <GraficaPrecios historial={historial.data} umbral={alerta && !alerta.fechaDisparo ? alerta.precioUmbral : undefined} />
            </div>
          )}
        </>
      ) : (
        <p className="mt-3 text-[0.9375rem] text-tinta-suave">Aún sin precio: Chip In lo revisa cada mañana.</p>
      )}

      <div className="mt-5">
        <MiAlerta key={alerta?.id ?? 'nueva'} grupoId={grupoId} alerta={alerta} precioActual={r.precioActual} />
      </div>

      {soyOrganizador && !completado && (
        <div className="mt-5 border-t border-linea pt-4">
          {quitando ? (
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
              Se borra también su historial de precios y las alertas de todo el grupo.
            </Confirmacion>
          ) : (
            <div className="flex flex-wrap gap-2">
              <Boton variante="secundario" tamano="compacto" onClick={() => setEditando(true)}>
                Cambiar regalo
              </Boton>
              <Boton variante="secundario" tamano="compacto" onClick={() => setQuitando(true)}>
                Quitar regalo
              </Boton>
            </div>
          )}
          {error && (
            <div className="mt-3">
              <Aviso tipo="error">{error}</Aviso>
            </div>
          )}
        </div>
      )}
    </>,
  )
}
