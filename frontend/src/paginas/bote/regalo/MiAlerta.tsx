import { useState } from 'react'
import { ApiError } from '../../../api/cliente'
import { erroresDeCampo, mensajeGeneral } from '../../../api/errores'
import {
  useDeleteGruposGrupoIdRegaloAlertasPrecioAlertaId,
  usePostGruposGrupoIdRegaloAlertasPrecio,
  usePutGruposGrupoIdRegaloAlertasPrecioAlertaId,
} from '../../../api/generated/endpoints/alertas-de-precio/alertas-de-precio'
import type { AlertaPrecioDTO } from '../../../api/generated/model'
import { Anuncio } from '../../../componentes/Anuncio'
import { Aviso } from '../../../componentes/Aviso'
import { Boton } from '../../../componentes/Boton'
import { Campo } from '../../../componentes/Campo'
import { euros, fechaCorta } from '../../../formato'
import { useFormulario } from '../../../formularios/useFormulario'
import { leerImporte, validarImporte } from '../../../formularios/validacion'
import { useRefrescarBote } from '../useBote'

// Mi alerta de precio (una por regalo y persona; la API responde 409 a la segunda). Chip In no manda avisos:
// la alerta salta en la página, y así se dice. Cambiar el umbral la rearma (PUT con activa: true).

export const MiAlerta = ({ grupoId, alerta, precioActual }: { grupoId: number; alerta?: AlertaPrecioDTO; precioActual?: number }) => {
  const crear = usePostGruposGrupoIdRegaloAlertasPrecio()
  const cambiar = usePutGruposGrupoIdRegaloAlertasPrecioAlertaId()
  const borrar = useDeleteGruposGrupoIdRegaloAlertasPrecioAlertaId()
  const refrescar = useRefrescarBote(grupoId)
  const [editando, setEditando] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [anuncio, setAnuncio] = useState({ texto: '', vez: 0 })
  const anunciar = (texto: string) => setAnuncio((a) => ({ texto, vez: a.vez + 1 }))
  const { valores, props, validar, marcar, reiniciar } = useFormulario(
    { umbral: alerta ? String(alerta.precioUmbral).replace('.', ',') : '' },
    { umbral: validarImporte('Escribe el precio que te interesa.') },
  )
  const ocupado = crear.isPending || cambiar.isPending || borrar.isPending

  const fallo = (e: unknown) => {
    const c = erroresDeCampo(e)
    if (c.precioUmbral) return marcar({ umbral: c.precioUmbral }, c.precioUmbral)
    if (e instanceof ApiError && e.status === 409) {
      refrescar()
      return setError('Ya tenías una alerta para este regalo: te la enseñamos.')
    }
    setError(mensajeGeneral(e))
  }

  const guardar = (ev: React.FormEvent) => {
    ev.preventDefault()
    if (ocupado) return
    setError(null)
    if (!validar()) return
    const data = { precioUmbral: leerImporte(valores.umbral), activa: true }
    const hecho = () => {
      setEditando(false)
      anunciar(`Alerta guardada: te avisamos aquí si baja de ${euros(data.precioUmbral)}.`)
      refrescar()
    }
    if (alerta?.id) cambiar.mutate({ grupoId, alertaId: alerta.id, data }, { onSuccess: hecho, onError: fallo })
    else crear.mutate({ grupoId, data }, { onSuccess: hecho, onError: fallo })
  }

  const quitar = () => {
    if (!alerta?.id || ocupado) return
    setError(null)
    borrar.mutate(
      { grupoId, alertaId: alerta.id },
      {
        onSuccess: () => {
          reiniciar()
          anunciar('Alerta borrada.')
          refrescar()
        },
        onError: fallo,
      },
    )
  }

  const formulario = (
    <form onSubmit={guardar} noValidate className="flex flex-wrap items-start gap-2">
      <Campo etiqueta="Avísame si baja de" inputMode="decimal" autoComplete="off" sufijo="€" className="w-40" {...props('umbral')} />
      <Boton type="submit" tamano="compacto" className="mt-[1.85rem]" cargando={crear.isPending || cambiar.isPending} textoCargando="Guardando…">
        {alerta ? 'Guardar' : 'Crear alerta'}
      </Boton>
      {alerta && (
        <Boton type="button" variante="secundario" tamano="compacto" className="mt-[1.85rem]" onClick={() => setEditando(false)}>
          Cancelar
        </Boton>
      )}
    </form>
  )

  return (
    <div className="border-t border-linea pt-4">
      <h3 className="text-[0.9375rem] font-semibold">Mi alerta de precio</h3>
      {!alerta ? (
        <>
          <p className="mt-1 mb-3 text-[0.9375rem] text-tinta-suave">Si baja de lo que digas, te lo marcamos aquí.</p>
          {formulario}
        </>
      ) : editando ? (
        <div className="mt-3">{formulario}</div>
      ) : (
        <>
          {alerta.fechaDisparo ? (
            <div className="mt-2">
              <Aviso tipo="info" titulo="¡Ha bajado!">
                Tu alerta de {euros(alerta.precioUmbral)} saltó el {fechaCorta(new Date(alerta.fechaDisparo))}
                {precioActual !== undefined && `; ahora está a ${euros(precioActual)}`}.
              </Aviso>
            </div>
          ) : (
            <p className="mt-1">
              {alerta.activa === false ? 'Pausada: ' : 'Te lo marcamos aquí si baja de '}
              <span className="cifra font-semibold">{euros(alerta.precioUmbral)}</span>.
            </p>
          )}
          <div className="mt-3 flex flex-wrap gap-2">
            <Boton variante="secundario" tamano="compacto" onClick={() => setEditando(true)}>
              {alerta.fechaDisparo ? 'Poner otro precio' : 'Cambiar precio'}
            </Boton>
            <Boton variante="secundario" tamano="compacto" onClick={quitar} cargando={borrar.isPending} textoCargando="Borrando…">
              Borrar alerta
            </Boton>
          </div>
        </>
      )}
      {error && (
        <div className="mt-3">
          <Aviso tipo="error">{error}</Aviso>
        </div>
      )}
      <Anuncio {...anuncio} />
    </div>
  )
}
