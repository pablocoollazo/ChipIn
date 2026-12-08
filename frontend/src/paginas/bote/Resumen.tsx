import type { AportacionDTO, GrupoDTO } from '../../api/generated/model'
import { Tarro } from '../../componentes/Tarro'
import { euros } from '../../formato'
import { iniciales, porConfirmacion } from './aportacion'

// El tarro del bote y su cifra. Una moneda por aportación confirmada, en el orden en que se confirmaron, con la
// inicial de quien la puso y un área proporcional a su importe: la de 30 € ocupa el triple que la de 10 €. Lleno hasta
// el hombro es la meta (o lo recaudado, si se ha pasado), así que el nivel sigue diciendo cuánto falta. Sin meta, lo
// juntado llena algo menos de la mitad. En la tapa, una por aportación que espera (sin pagar o por confirmar).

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
  // Sin objetivo (ni importe ni precio del regalo todavía) no hay "de" ni "faltan": solo lo juntado
  const objetivo = bote.objetivo
  const falta = objetivo !== undefined ? objetivo - total : undefined
  const confirmadas = aportaciones.filter((a) => a.estado === 'CONFIRMADA').sort(porConfirmacion)
  const lleno = objetivo ? Math.max(objetivo, total) : total * 2.5
  const proporcionales = {
    monedas: confirmadas.map((a) => ({ inicial: iniciales(nombres.get(a.usuarioId)), importe: a.importe })),
    lleno: lleno || 1,
  }
  const esperando = aportaciones.filter((a) => a.estado === 'PENDIENTE' || a.estado === 'MARCADA_PAGADA')

  return (
    <section aria-labelledby="titulo-recaudado" className="flex flex-col items-center text-center xl:items-start xl:text-left">
      <Tarro
        className="h-[clamp(13rem,40vh,26rem)] w-auto"
        fondo="papel"
        radio={RADIO}
        confirmadas={[]}
        proporcionales={proporcionales}
        pendientes={esperando.map((a) => iniciales(nombres.get(a.usuarioId)))}
      />
      <h2 id="titulo-recaudado" className="sr-only">
        Recaudado
      </h2>
      <p className="cifra mt-5 leading-none font-extrabold tracking-[-0.03em]">
        <span className="text-[3.25rem]">{euros(total)}</span>{' '}
        <span className="text-[1.5rem] font-semibold tracking-[-0.01em] text-tinta-suave">
          {objetivo !== undefined ? `de ${euros(objetivo)}` : 'juntados'}
        </span>
      </p>
      <p className="mt-2 text-[1.0625rem]">
        {falta === undefined ? (
          <span className="text-tinta-suave">La meta será el precio del regalo</span>
        ) : falta > 0 ? (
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
