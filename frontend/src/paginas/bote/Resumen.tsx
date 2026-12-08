import type { AportacionDTO, GrupoDTO } from '../../api/generated/model'
import { Tarro } from '../../componentes/Tarro'
import { euros } from '../../formato'
import { monedasParaNivel } from '../../componentes/monedas'
import { iniciales, monedasPorPersona } from './aportacion'

// El tarro del bote y su cifra. Se llena como la cifra: las monedas son proporcionales a lo recaudado sobre el
// objetivo (igual que en la lista de botes), y cada una lleva la inicial de quien la puso, repartidas según lo que
// ha puesto cada uno. En la tapa, una por aportación que espera (sin pagar o por confirmar).

const RADIO = 30

export const Resumen = ({
  bote,
  aportaciones,
  nombres,
}: {
  bote: GrupoDTO
  aportaciones: AportacionDTO[]
  nombres: Map<number | undefined, string>
}) => {
  const total = bote.totalRecaudado ?? 0
  const falta = bote.importeObjetivo - total
  const monedas = monedasPorPersona(aportaciones, monedasParaNivel(total / bote.importeObjetivo, RADIO).length, (id) =>
    iniciales(nombres.get(id)),
  )
  const esperando = aportaciones.filter((a) => a.estado === 'PENDIENTE' || a.estado === 'MARCADA_PAGADA')

  return (
    <section aria-labelledby="titulo-recaudado" className="flex flex-col items-center text-center xl:items-start xl:text-left">
      <Tarro
        className="h-[clamp(13rem,40vh,26rem)] w-auto"
        fondo="papel"
        radio={RADIO}
        confirmadas={monedas}
        pendientes={esperando.map((a) => iniciales(nombres.get(a.usuarioId)))}
      />
      <h2 id="titulo-recaudado" className="sr-only">
        Recaudado
      </h2>
      <p className="cifra mt-5 leading-none font-extrabold tracking-[-0.03em]">
        <span className="text-[3.25rem]">{euros(total)}</span>{' '}
        <span className="text-[1.5rem] font-semibold tracking-[-0.01em] text-tinta-suave">de {euros(bote.importeObjetivo)}</span>
      </p>
      <p className="mt-2 text-[1.0625rem]">
        {falta > 0 ? (
          <>
            Faltan <span className="cifra font-semibold">{euros(falta)}</span>
          </>
        ) : (
          'Objetivo cubierto'
        )}
        {esperando.length > 0 && (
          <span className="text-tinta-suave">
            {' '}
            · {esperando.length === 1 ? '1 aportación espera' : `${esperando.length} aportaciones esperan`} en la tapa
          </span>
        )}
      </p>
    </section>
  )
}
