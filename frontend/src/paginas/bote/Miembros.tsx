import type { AportacionDTO, MiembroDTO } from '../../api/generated/model'
import { euros } from '../../formato'
import { iniciales } from './aportacion'

// Quién está en el bote y cuánto ha puesto ya cada uno (solo cuentan las confirmadas, como el total).

export const Miembros = ({
  miembros,
  aportaciones,
  creadorId,
  usuarioId,
}: {
  miembros: MiembroDTO[]
  aportaciones: AportacionDTO[]
  creadorId?: number
  usuarioId: number
}) => {
  const puesto = new Map<number | undefined, number>()
  for (const a of aportaciones) if (a.estado === 'CONFIRMADA') puesto.set(a.usuarioId, (puesto.get(a.usuarioId) ?? 0) + a.importe)
  // Quien organiza primero, luego yo, luego el resto por orden de llegada.
  const orden = (m: MiembroDTO) => (m.usuarioId === creadorId ? 0 : m.usuarioId === usuarioId ? 1 : 2)
  const lista = [...miembros].sort((a, b) => orden(a) - orden(b) || (a.fechaUnion ?? '').localeCompare(b.fechaUnion ?? ''))

  return (
    <section aria-labelledby="titulo-miembros">
      <h2 id="titulo-miembros" className="font-titulo text-[1.5rem] leading-tight font-bold">
        En el bote <span className="text-tinta-suave">· {miembros.length}</span>
      </h2>
      <ul className="mt-3 grid gap-x-6 sm:grid-cols-2">
        {lista.map((m) => {
          const cuanto = puesto.get(m.usuarioId) ?? 0
          return (
            <li key={m.usuarioId} className="flex items-center gap-3 border-b border-linea py-3">
              <span
                aria-hidden="true"
                className="grid size-10 shrink-0 place-items-center rounded-full border-2 border-tinta bg-tomate font-titulo text-[0.875rem] font-bold text-[#1f1b16]"
              >
                {iniciales(m.nombre)}
              </span>
              <span className="min-w-0 flex-1">
                <span className="block truncate font-semibold">
                  {m.nombre}
                  {m.usuarioId === usuarioId && <span className="font-normal text-tinta-suave"> (tú)</span>}
                </span>
                <span className="block text-[0.875rem] text-tinta-suave">
                  {m.usuarioId === creadorId ? 'Organiza · ' : ''}
                  {cuanto > 0 ? `Ha puesto ${euros(cuanto)}` : 'Aún no ha puesto nada'}
                </span>
              </span>
            </li>
          )
        })}
      </ul>
    </section>
  )
}
