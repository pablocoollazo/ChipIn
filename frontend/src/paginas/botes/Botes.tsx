import { Link } from 'react-router'
import { mensajeGeneral } from '../../api/errores'
import type { GrupoDTO } from '../../api/generated/model'
import { useUsuarioId } from '../../auth/sesion'
import { Aviso } from '../../componentes/Aviso'
import { Boton } from '../../componentes/Boton'
import { claseBoton } from '../../componentes/claseBoton'
import { EstadoBote } from '../../componentes/EstadoBote'
import { monedasParaNivel } from '../../componentes/monedas'
import { Tarro } from '../../componentes/Tarro'
import { useTitulo } from '../../componentes/useTitulo'
import { useMisBotes } from './useMisBotes'
import { euros, fechaCorta, hoy, leerFecha } from '../../formato'

// /botes: mis botes (GET /usuarios/{id}/grupos, paginado; ver useMisBotes).

const RADIO_MONEDA = 34

/** "Hasta el 20 dic" o "Plazo acabado el 20 dic"; solo mientras el bote está abierto. */
const textoPlazo = ({ estado, fechaLimite }: GrupoDTO) => {
  if (estado !== 'ABIERTO' || !fechaLimite) return null
  const fecha = leerFecha(fechaLimite)
  return fecha < hoy() ? `Plazo acabado el ${fechaCorta(fecha)}` : `Hasta el ${fechaCorta(fecha)}`
}

const TarjetaBote = ({ bote, organizasTu }: { bote: GrupoDTO; organizasTu: boolean }) => {
  const total = bote.totalRecaudado ?? 0
  const plazo = textoPlazo(bote)
  return (
    <Link
      to={`/botes/${bote.id}`}
      className="flex h-full items-center gap-4 rounded-2xl border border-linea bg-superficie py-4 pr-5 pl-4 shadow-[0_1px_2px_rgba(31,27,22,0.05)] transition-[border-color,box-shadow] duration-150 hover:border-borde-campo hover:shadow-[0_6px_18px_-10px_rgba(31,27,22,0.3)]"
    >
      <Tarro
        className="h-[5.75rem] w-auto shrink-0"
        fondo="papel"
        radio={RADIO_MONEDA}
        confirmadas={monedasParaNivel(bote.objetivo ? total / bote.objetivo : 0, RADIO_MONEDA)}
        pendientes={[]}
      />
      <div className="min-w-0 flex-1">
        <h2 className="line-clamp-2 font-titulo text-[1.1875rem] leading-snug font-semibold [overflow-wrap:anywhere]">
          {bote.nombre}
        </h2>
        <p className="cifra mt-1">
          <span className="text-[1.375rem] font-bold">{euros(total)}</span>{' '}
          <span className="text-tinta-suave">{bote.objetivo ? `de ${euros(bote.objetivo)}` : 'juntados'}</span>
        </p>
        <p className="mt-2 flex flex-wrap items-center gap-x-3 gap-y-1.5 text-[0.875rem] text-tinta-suave">
          <EstadoBote estado={bote.estado} />
          {plazo && <span>{plazo}</span>}
          {organizasTu && <span>Organizas tú</span>}
        </p>
      </div>
    </Link>
  )
}

const Esqueleto = () => (
  <ul aria-hidden="true" className="grid gap-4 sm:grid-cols-[repeat(auto-fill,minmax(22rem,1fr))]">
    {[0, 1, 2].map((i) => (
      <li key={i} className="flex items-center gap-4 rounded-2xl border border-linea bg-superficie p-4">
        <Tarro className="h-[5.75rem] w-auto shrink-0 opacity-40" fondo="papel" confirmadas={[]} pendientes={[]} />
        <div className="flex-1 space-y-3 motion-safe:animate-pulse">
          <div className="h-4 w-3/4 rounded bg-linea" />
          <div className="h-5 w-1/2 rounded bg-linea" />
          <div className="h-4 w-1/3 rounded bg-linea" />
        </div>
      </li>
    ))}
  </ul>
)

const SinBotes = () => (
  <section aria-labelledby="sin-botes" className="mx-auto flex max-w-[36rem] flex-col items-center pt-4 text-center sm:pt-10">
    <Tarro className="h-40 w-auto sm:h-48" fondo="papel" confirmadas={[]} pendientes={[]} />
    <h2 id="sin-botes" className="mt-6 font-titulo text-[1.75rem] leading-tight font-bold">
      Aún no tienes botes
    </h2>
    <p className="mt-2 max-w-[28rem] text-[1.0625rem] text-tinta-suave">
      Un bote es una meta entre amigos: cada uno pone su parte y quien organiza la confirma.
    </p>
    <div className="mt-8 grid w-full gap-6 text-left sm:grid-cols-2 sm:gap-4">
      <div>
        <Link to="/botes/nuevo" className={`${claseBoton('principal')} w-full`}>
          Crear bote
        </Link>
        <p className="mt-2 text-[0.9375rem] text-tinta-suave">Lo organizas tú y pasas el código al grupo.</p>
      </div>
      <div>
        <Link to="/unirse" className={`${claseBoton('secundario')} w-full`}>
          Unirme con código
        </Link>
        <p className="mt-2 text-[0.9375rem] text-tinta-suave">Si alguien te ha pasado un código o un enlace.</p>
      </div>
    </div>
  </section>
)

export const Botes = () => {
  useTitulo('Mis botes')
  const usuarioId = useUsuarioId()!
  const botes = useMisBotes(usuarioId)
  const lista = botes.data?.pages.flatMap((p) => p.content) ?? []
  const total = botes.data?.pages[0]?.page.totalElements ?? 0

  return (
    <div className="mx-auto max-w-[100rem]">
      <div className="flex flex-wrap items-baseline gap-x-4 gap-y-1">
        <h1 className="font-titulo text-[2rem] leading-tight font-bold tracking-[-0.02em] sm:text-[2.5rem]">Mis botes</h1>
        {total > 0 && <p className="text-tinta-suave">{total === 1 ? '1 bote' : `${total} botes`}</p>}
      </div>

      {total > 0 && (
        <div className="mt-5 grid grid-cols-2 gap-3 lg:hidden">
          <Link to="/botes/nuevo" className={claseBoton('principal', 'compacto')}>
            Crear bote
          </Link>
          <Link to="/unirse" className={claseBoton('secundario', 'compacto')}>
            Unirme con código
          </Link>
        </div>
      )}

      <div className="mt-6 lg:mt-8" aria-busy={botes.isPending}>
        {botes.isPending ? (
          <>
            <p className="sr-only">Cargando tus botes…</p>
            <Esqueleto />
          </>
        ) : botes.isError && lista.length === 0 ? (
          <div className="max-w-[32rem] space-y-3">
            <Aviso tipo="error">No hemos podido cargar tus botes. {mensajeGeneral(botes.error)}</Aviso>
            <Boton variante="secundario" tamano="compacto" onClick={() => botes.refetch()} cargando={botes.isFetching} textoCargando="Reintentando…">
              Reintentar
            </Boton>
          </div>
        ) : lista.length === 0 ? (
          <SinBotes />
        ) : (
          <>
            <ul className="grid gap-4 sm:grid-cols-[repeat(auto-fill,minmax(22rem,1fr))]">
              {lista.map((bote) => (
                <li key={bote.id}>
                  <TarjetaBote bote={bote} organizasTu={bote.creadorId === usuarioId} />
                </li>
              ))}
            </ul>
            {botes.hasNextPage && (
              <Boton
                variante="secundario"
                tamano="compacto"
                className="mt-6"
                onClick={() => botes.fetchNextPage()}
                cargando={botes.isFetchingNextPage}
                textoCargando="Cargando…"
              >
                Ver más botes ({total - lista.length})
              </Boton>
            )}
          </>
        )}
      </div>
    </div>
  )
}
