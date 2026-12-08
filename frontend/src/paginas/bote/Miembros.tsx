import { useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { useNavigate } from 'react-router'
import { ApiError } from '../../api/cliente'
import { mensajeGeneral } from '../../api/errores'
import {
  useDeleteGruposIdMiembrosUsuarioId,
  usePatchGruposIdMiembrosUsuarioId,
} from '../../api/generated/endpoints/grupos/grupos'
import type { AportacionDTO, GrupoDTO, MiembroDTO } from '../../api/generated/model'
import { Aviso } from '../../componentes/Aviso'
import { Boton } from '../../componentes/Boton'
import { Campo } from '../../componentes/Campo'
import { Confirmacion } from '../../componentes/Confirmacion'
import { euros } from '../../formato'
import { leerImporte, validarImporte } from '../../formularios/validacion'
import { iniciales } from './aportacion'
import { parteDe } from './partes'
import { tipoError, useRefrescarBote } from './useBote'

// Quién está en el bote y cuánto ha puesto ya cada uno (solo cuentan las confirmadas, como el total).
// Quien organiza puede poner una cuota orientativa a cada miembro (PATCH /cuotaAsignada) y expulsar a quien no tenga
// aportaciones; el resto puede salirse del bote con la misma condición (DELETE /grupos/{id}/miembros/{usuarioId}).
// La cuota no obliga a nada: se puede aportar más, menos o varias veces.

const claseAccion =
  'text-[0.9375rem] font-semibold text-tinta-suave underline decoration-linea underline-offset-4 hover:text-tinta hover:decoration-tinta'

const errorMiembro = (e: unknown, yo: boolean) => {
  const tipo = e instanceof ApiError ? tipoError(e.body) : undefined
  if (tipo === 'miembro-con-aportaciones')
    return yo ? 'No puedes salir: tienes aportaciones en este bote.' : 'No se puede expulsar a alguien con aportaciones en el bote.'
  if (tipo === 'creador-no-salir-expulsado') return 'Quien organiza el bote no puede salir de él.'
  if (e instanceof ApiError && e.status === 403) return 'Solo quien organiza el bote puede hacer esto.'
  return mensajeGeneral(e)
}

const EditarCuota = ({ grupoId, miembro, onFin }: { grupoId: number; miembro: MiembroDTO; onFin: () => void }) => {
  const cambiar = usePatchGruposIdMiembrosUsuarioId()
  const refrescar = useRefrescarBote(grupoId)
  const [texto, setTexto] = useState(miembro.cuotaAsignada != null ? String(miembro.cuotaAsignada).replace('.', ',') : '')
  const [error, setError] = useState<string | undefined>()

  const enviar = (quitar: boolean) => {
    if (!quitar) {
      const fallo = validarImporte('Escribe cuánto le toca.')(texto)
      if (fallo) return setError(fallo)
    }
    setError(undefined)
    cambiar.mutate(
      {
        id: grupoId,
        usuarioId: miembro.usuarioId!,
        data: [quitar ? { op: 'remove', path: '/cuotaAsignada' } : { op: 'replace', path: '/cuotaAsignada', value: leerImporte(texto) }],
      },
      { onSuccess: () => onFin(), onError: (e) => setError(errorMiembro(e, false)), onSettled: () => refrescar() },
    )
  }

  return (
    <form
      noValidate
      onSubmit={(e) => {
        e.preventDefault()
        enviar(false)
      }}
      className="mt-3 flex flex-col gap-3"
    >
      <Campo
        etiqueta={`Parte de ${miembro.nombre}`}
        ayuda="Sustituye al reparto a partes iguales para esta persona."
        inputMode="decimal"
        autoComplete="off"
        sufijo="€"
        autoFocus
        value={texto}
        error={error}
        onChange={(e) => setTexto(e.target.value)}
      />
      <div className="flex flex-wrap gap-2">
        <Boton type="submit" tamano="compacto" cargando={cambiar.isPending} textoCargando="Guardando…">
          Guardar
        </Boton>
        {miembro.cuotaAsignada != null && (
          <Boton type="button" variante="secundario" tamano="compacto" disabled={cambiar.isPending} onClick={() => enviar(true)}>
            Volver al reparto
          </Boton>
        )}
        <button type="button" onClick={onFin} className="h-11 rounded-[10px] px-4 font-semibold hover:bg-[color-mix(in_srgb,var(--tinta)_7%,transparent)]">
          Cancelar
        </button>
      </div>
    </form>
  )
}

const FilaMiembro = ({
  grupoId,
  miembro,
  puesto,
  tieneAportaciones,
  esCreador,
  esYo,
  soyOrganizador,
  parte,
}: {
  parte?: number
  grupoId: number
  miembro: MiembroDTO
  puesto: number
  tieneAportaciones: boolean
  esCreador: boolean
  esYo: boolean
  soyOrganizador: boolean
}) => {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const refrescar = useRefrescarBote(grupoId)
  const quitar = useDeleteGruposIdMiembrosUsuarioId()
  const [modo, setModo] = useState<'nada' | 'cuota' | 'quitar'>('nada')
  const [error, setError] = useState<string | null>(null)

  const puedeQuitar = !esCreador && (esYo || soyOrganizador)

  const confirmarQuitar = () => {
    setError(null)
    quitar.mutate(
      { id: grupoId, usuarioId: miembro.usuarioId! },
      {
        onSuccess: () => {
          setModo('nada')
          if (esYo) {
            queryClient.removeQueries({ predicate: ({ queryKey }) => String(queryKey[0]).startsWith(`/grupos/${grupoId}`) })
            queryClient.invalidateQueries({ predicate: ({ queryKey }) => String(queryKey[0]).endsWith('/grupos') })
            navigate('/botes', { replace: true })
          } else refrescar()
        },
        onError: (e) => {
          setModo('nada')
          setError(errorMiembro(e, esYo))
        },
      },
    )
  }

  return (
    <li className="border-b border-linea py-3">
      <div className="flex items-center gap-3">
        <span
          aria-hidden="true"
          className="grid size-10 shrink-0 place-items-center rounded-full border-2 border-tinta bg-tomate font-titulo text-[0.875rem] font-bold text-[#1f1b16]"
        >
          {iniciales(miembro.nombre)}
        </span>
        <span className="min-w-0 flex-1">
          <span className="block truncate font-semibold">
            {miembro.nombre}
            {esYo && <span className="font-normal text-tinta-suave"> (tú)</span>}
          </span>
          <span className="block text-[0.875rem] text-tinta-suave">
            {esCreador ? 'Organiza · ' : ''}
            {puesto > 0 ? `Ha puesto ${euros(puesto)}` : 'Aún no ha puesto nada'}
            {parte !== undefined && (
              <>
                {' · '}
                <span className="cifra">Le toca {euros(parte)}</span>
              </>
            )}
          </span>
        </span>
      </div>

      {modo === 'nada' && (soyOrganizador || puedeQuitar) && (
        <div className="mt-2 flex flex-wrap gap-x-5 gap-y-1 pl-13">
          {soyOrganizador && (
            <button type="button" className={claseAccion} onClick={() => setModo('cuota')}>
              Cambiar su parte
            </button>
          )}
          {puedeQuitar &&
            (tieneAportaciones ? (
              <span className="text-[0.875rem] text-tinta-suave">
                {esYo ? 'No puedes salir: tienes aportaciones' : 'Tiene aportaciones: no se puede expulsar'}
              </span>
            ) : (
              <button type="button" className={claseAccion} onClick={() => setModo('quitar')}>
                {esYo ? 'Salir del bote' : 'Expulsar'}
              </button>
            ))}
        </div>
      )}

      {modo === 'cuota' && <EditarCuota grupoId={grupoId} miembro={miembro} onFin={() => setModo('nada')} />}
      {modo === 'quitar' && (
        <div className="mt-3">
          <Confirmacion
            pregunta={esYo ? '¿Salir del bote?' : `¿Expulsar a ${miembro.nombre}?`}
            textoSi={esYo ? 'Sí, salir' : 'Sí, expulsar'}
            textoCargando={esYo ? 'Saliendo…' : 'Expulsando…'}
            cargando={quitar.isPending}
            onSi={confirmarQuitar}
            onNo={() => setModo('nada')}
          >
            {esYo
              ? 'Se borrarán tus alertas de precio. Para volver necesitarás el código.'
              : 'Se borrarán sus alertas de precio. Podrá volver a unirse si tiene el código y el bote sigue abierto.'}
          </Confirmacion>
        </div>
      )}
      {error && (
        <div className="mt-3">
          <Aviso tipo="error">{error}</Aviso>
        </div>
      )}
    </li>
  )
}

export const Miembros = ({
  bote,
  grupoId,
  miembros,
  aportaciones,
  creadorId,
  usuarioId,
}: {
  bote: GrupoDTO
  grupoId: number
  miembros: MiembroDTO[]
  aportaciones: AportacionDTO[]
  creadorId?: number
  usuarioId: number
}) => {
  const puesto = new Map<number | undefined, number>()
  const conAportaciones = new Set<number | undefined>()
  for (const a of aportaciones) {
    conAportaciones.add(a.usuarioId)
    if (a.estado === 'CONFIRMADA') puesto.set(a.usuarioId, (puesto.get(a.usuarioId) ?? 0) + a.importe)
  }
  // Quien organiza primero, luego yo, luego el resto por orden de llegada.
  const orden = (m: MiembroDTO) => (m.usuarioId === creadorId ? 0 : m.usuarioId === usuarioId ? 1 : 2)
  const lista = [...miembros].sort((a, b) => orden(a) - orden(b) || (a.fechaUnion ?? '').localeCompare(b.fechaUnion ?? ''))
  const soyOrganizador = creadorId === usuarioId

  return (
    <section aria-labelledby="titulo-miembros">
      <h2 id="titulo-miembros" className="font-titulo text-[1.5rem] leading-tight font-bold">
        En el bote <span className="text-tinta-suave">· {miembros.length}</span>
      </h2>
      <ul className="mt-3 grid items-start gap-x-6 sm:grid-cols-2">
        {lista.map((m) => (
          <FilaMiembro
            key={m.usuarioId}
            grupoId={grupoId}
            miembro={m}
            puesto={puesto.get(m.usuarioId) ?? 0}
            tieneAportaciones={conAportaciones.has(m.usuarioId)}
            esCreador={m.usuarioId === creadorId}
            esYo={m.usuarioId === usuarioId}
            soyOrganizador={soyOrganizador}
            parte={parteDe(bote, m)}
          />
        ))}
      </ul>
    </section>
  )
}
