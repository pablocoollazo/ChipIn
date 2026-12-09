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
import { Confirmacion } from '../../../componentes/Confirmacion'
import { euros, fechaCorta } from '../../../formato'
import { useFormulario } from '../../../formularios/useFormulario'
import { leerImporte, validarImporte } from '../../../formularios/validacion'
import { useRefrescarBote } from '../useBote'

// Mi alerta de precio (una por regalo y persona; la API responde 409 a la segunda). Chip In no manda avisos:
// la alerta salta en la página, y así se dice. Cambiar el umbral la rearma (PUT con activa: true).

const claseEnlaceSuave =
  'text-[0.9375rem] font-semibold text-tinta-suave underline decoration-linea underline-offset-4 hover:text-tinta hover:decoration-tinta'

export const MiAlerta = ({ grupoId, alerta }: { grupoId: number; alerta?: AlertaPrecioDTO }) => {
  const crear = usePostGruposGrupoIdRegaloAlertasPrecio()
  const cambiar = usePutGruposGrupoIdRegaloAlertasPrecioAlertaId()
  const borrar = useDeleteGruposGrupoIdRegaloAlertasPrecioAlertaId()
  const refrescar = useRefrescarBote(grupoId)
  const [editando, setEditando] = useState(false)
  const [quitando, setQuitando] = useState(false)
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
          setQuitando(false)
          reiniciar()
          anunciar('Alerta borrada.')
          refrescar()
        },
        onError: (e) => {
          setQuitando(false)
          fallo(e)
        },
      },
    )
  }

  const formulario = (
    <form onSubmit={guardar} noValidate className="flex flex-wrap items-start gap-2">
      <Campo etiqueta="Avísame si baja de" inputMode="decimal" autoComplete="off" sufijo="€" className="w-40" {...props('umbral')} />
      <Boton type="submit" variante="secundario" tamano="compacto" className="mt-[1.85rem]" cargando={crear.isPending || cambiar.isPending} textoCargando="Guardando…">
        {alerta ? 'Guardar' : 'Avisarme'}
      </Boton>
      {alerta && (
        <button type="button" className="mt-[1.85rem] h-11 rounded-[10px] px-3 font-semibold hover:bg-[color-mix(in_srgb,var(--tinta)_7%,transparent)]" onClick={() => setEditando(false)}>
          Cancelar
        </button>
      )}
    </form>
  )

  // Quitarla pide confirmación, como el resto de cosas que no se pueden deshacer
  const enlaces = quitando ? (
    <Confirmacion
      pregunta="¿Quitar la alerta?"
      textoSi="Sí, quitarla"
      textoCargando="Quitando…"
      cargando={borrar.isPending}
      onNo={() => setQuitando(false)}
      onSi={quitar}
    />
  ) : (
    <span className="flex gap-4">
      <button type="button" className={claseEnlaceSuave} onClick={() => setEditando(true)}>
        Cambiar
      </button>
      <button type="button" className={claseEnlaceSuave} onClick={() => setQuitando(true)}>
        Quitar
      </button>
    </span>
  )

  return (
    <div>
      {!alerta || editando ? (
        formulario
      ) : alerta.fechaDisparo ? (
        <div className="rounded-[10px] border-[1.5px] border-mostaza bg-[color-mix(in_srgb,var(--mostaza)_22%,var(--superficie))] px-4 py-3">
          <p>
            <strong className="font-semibold">¡Ha bajado!</strong> Ya está por debajo de tus{' '}
            <span className="cifra font-semibold">{euros(alerta.precioUmbral)}</span>
            <span className="text-tinta-suave"> · {fechaCorta(new Date(alerta.fechaDisparo))}</span>
          </p>
          <div className="mt-2">{enlaces}</div>
        </div>
      ) : (
        <div className="flex flex-wrap items-baseline gap-x-4 gap-y-1">
          <p>
            Te avisamos si baja de <span className="cifra font-semibold">{euros(alerta.precioUmbral)}</span>
          </p>
          {enlaces}
        </div>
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
