import { Link, useLocation, useParams } from 'react-router'
import { ApiError } from '../../api/cliente'
import { mensajeGeneral } from '../../api/errores'
import { useUsuarioId } from '../../auth/sesion'
import { Aviso } from '../../componentes/Aviso'
import { Boton } from '../../componentes/Boton'
import { claseBoton } from '../../componentes/claseBoton'
import { EstadoBote } from '../../componentes/EstadoBote'
import { Tarro } from '../../componentes/Tarro'
import { useTitulo } from '../../componentes/useTitulo'
import { fechaCorta, hoy, leerFecha } from '../../formato'
import { claseEnlace } from '../acceso/MarcoAcceso'
import { nombresPorId, sinResolver } from './aportacion'
import { Aportaciones } from './Aportaciones'
import { CompartirCodigo } from './CompartirCodigo'
import { GestionEstado } from './GestionEstado'
import { Miembros } from './Miembros'
import { NuevaAportacion } from './NuevaAportacion'
import { Regalo } from './regalo/Regalo'
import { leQueda } from './partes'
import { Reparto } from './Reparto'
import { Resumen } from './Resumen'
import { useBote } from './useBote'

// /botes/:id, la pantalla principal. Escritorio (desde 1280) en dos columnas (PRODUCT.md): a la izquierda el tarro, la
// cifra, el código y el estado; a la derecha apuntar, confirmar, la lista de aportaciones y los miembros.
// Móvil en una columna, en ese mismo orden, con un atajo a "Apuntar" bajo la cifra.

const NoDisponible = ({ titulo, texto, accion }: { titulo: string; texto: string; accion?: React.ReactNode }) => (
  <div className="mx-auto flex max-w-[32rem] flex-col items-center pt-8 text-center">
    <Tarro className="h-36 w-auto" fondo="papel" confirmadas={[]} pendientes={[]} />
    <h1 className="mt-6 font-titulo text-[1.75rem] leading-tight font-bold">{titulo}</h1>
    <p className="mt-2 text-tinta-suave">{texto}</p>
    <div className="mt-6 flex flex-wrap justify-center gap-3">
      {accion}
      <Link to="/botes" className={claseBoton('secundario', 'compacto')}>
        Volver a mis botes
      </Link>
    </div>
  </div>
)

export const Bote = () => {
  const id = Number(useParams().id)
  const { state } = useLocation()
  const usuarioId = useUsuarioId()!
  const { grupo, miembros, aportaciones } = useBote(id)
  const bote = grupo.data
  useTitulo(bote?.nombre ?? 'Bote')

  if (!Number.isInteger(id) || (grupo.error instanceof ApiError && grupo.error.status === 404)) {
    return <NoDisponible titulo="Este bote no existe" texto="Puede que lo hayan borrado o que el enlace esté mal copiado." />
  }
  if (grupo.error instanceof ApiError && grupo.error.status === 403) {
    return (
      <NoDisponible
        titulo="No estás en este bote"
        texto="Para verlo, únete con el código que te ha pasado quien lo organiza."
        accion={
          <Link to="/unirse" className={claseBoton('principal', 'compacto')}>
            Unirme con código
          </Link>
        }
      />
    )
  }
  if (grupo.isError) {
    return (
      <div className="max-w-[32rem] space-y-3">
        <Aviso tipo="error">No hemos podido cargar el bote. {mensajeGeneral(grupo.error)}</Aviso>
        <Boton variante="secundario" tamano="compacto" onClick={() => grupo.refetch()}>
          Reintentar
        </Boton>
      </div>
    )
  }
  if (!bote) {
    return (
      <div aria-busy="true" className="flex flex-col items-center pt-10 lg:items-start">
        <p className="sr-only">Cargando el bote…</p>
        <Tarro className="h-56 w-auto opacity-40 motion-safe:animate-pulse" fondo="papel" confirmadas={[]} pendientes={[]} />
      </div>
    )
  }

  const listaAportaciones = aportaciones.data?.content ?? []
  const listaMiembros = miembros.data ?? []
  const nombres = nombresPorId(listaMiembros)
  const soyOrganizador = bote.creadorId === usuarioId
  const abierto = bote.estado === 'ABIERTO'
  const organizador = nombres.get(bote.creadorId)
  const plazo = bote.fechaLimite ? leerFecha(bote.fechaLimite) : null
  const recienCreado = (state as { recienCreado?: boolean } | null)?.recienCreado
  const sugerido = leQueda(bote, listaMiembros.find((m) => m.usuarioId === usuarioId), listaAportaciones)

  return (
    <div className="mx-auto max-w-[100rem]">
      <Link to="/botes" className={`${claseEnlace} text-[0.9375rem]`}>
        Mis botes
      </Link>

      <header className="mt-4">
        <h1 className="font-titulo text-[2rem] leading-[1.1] font-bold tracking-[-0.02em] [overflow-wrap:anywhere] sm:text-[2.75rem]">
          {bote.nombre}
        </h1>
        <p className="mt-3 flex flex-wrap items-center gap-x-4 gap-y-2 text-tinta-suave">
          <EstadoBote estado={bote.estado} />
          {plazo && (
            <span>
              {abierto && plazo < hoy() ? 'Plazo acabado el ' : 'Hasta el '}
              {fechaCorta(plazo)}
            </span>
          )}
          <span>{soyOrganizador ? 'Lo organizas tú' : organizador ? `Organiza ${organizador}` : ''}</span>
        </p>
        {bote.descripcion && <p className="mt-4 max-w-[60ch] text-[1.0625rem] whitespace-pre-line">{bote.descripcion}</p>}
      </header>

      {recienCreado && (
        <div className="mt-6 max-w-[40rem]">
          <Aviso tipo="info" titulo="Bote creado.">
            Ahora pasa el código al grupo para que se unan.
          </Aviso>
        </div>
      )}

      {/* Izquierda, el bote en sí: tarro, cifra, código y estado. Derecha, lo que se hace con él: el regalo, apuntar y
          confirmar aportaciones, y quién está. En móvil, una columna en ese orden. */}
      <div className="mt-8 grid gap-10 xl:grid-cols-[minmax(0,24rem)_minmax(0,1fr)] xl:gap-14 2xl:grid-cols-[minmax(0,28rem)_minmax(0,1fr)] 2xl:gap-20">
        <div className="space-y-6 xl:sticky xl:top-8 xl:self-start">
          <Resumen bote={bote} aportaciones={listaAportaciones} nombres={nombres} />
          <Reparto key={bote.personasPrevistas ?? 0} bote={bote} soyOrganizador={soyOrganizador} />
          {abierto && (
            <a href="#aportar" className={`${claseBoton('principal')} w-full xl:hidden`}>
              Apuntar mi aportación
            </a>
          )}
          {bote.codigoInvitacion && <CompartirCodigo codigo={bote.codigoInvitacion} nombre={bote.nombre} abierto={abierto} />}
          {soyOrganizador && <GestionEstado bote={bote} sinResolver={listaAportaciones.filter(sinResolver).length} />}
        </div>

        <div className="@container min-w-0 space-y-10">
          <Regalo bote={bote} soyOrganizador={soyOrganizador} />
          {(aportaciones.isError || miembros.isError) && (
            <Aviso tipo="error">No hemos podido cargar todo el bote. {mensajeGeneral(aportaciones.error ?? miembros.error)}</Aviso>
          )}
          <Aportaciones
            formulario={
              abierto && (
                // Con otra parte sugerida (tras apuntar, o si cambia el reparto), el formulario empieza de nuevo con ella.
                <NuevaAportacion
                  key={sugerido ?? 'sin-parte'}
                  grupoId={id}
                  organizador={soyOrganizador ? null : (organizador ?? '')}
                  sugerido={sugerido}
                />
              )
            }
            grupoId={id}
            aportaciones={listaAportaciones}
            nombres={nombres}
            usuarioId={usuarioId}
            soyOrganizador={soyOrganizador}
            completado={bote.estado === 'COMPLETADO'}
          />
          <Miembros bote={bote} grupoId={id} miembros={listaMiembros} aportaciones={listaAportaciones} creadorId={bote.creadorId} usuarioId={usuarioId} />
        </div>
      </div>
    </div>
  )
}
