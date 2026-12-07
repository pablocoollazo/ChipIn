import { useLocation, useParams } from 'react-router'
import { useGetGruposId } from '../../api/generated/endpoints/grupos/grupos'
import { Aviso } from '../../componentes/Aviso'
import { EstadoBote } from '../../componentes/EstadoBote'
import { useTitulo } from '../../componentes/useTitulo'
import { euros } from '../../formato'
import { CompartirCodigo } from './CompartirCodigo'

// /botes/:id — en construcción: cabecera y código para compartir.
export const Bote = () => {
  const id = Number(useParams().id)
  const { state } = useLocation()
  const bote = useGetGruposId(id).data
  useTitulo(bote?.nombre ?? 'Bote')
  if (!bote) return null
  return (
    <div className="mx-auto max-w-[40rem] space-y-6">
      {(state as { recienCreado?: boolean } | null)?.recienCreado && (
        <Aviso tipo="info" titulo="Bote creado.">
          Ahora pasa el código al grupo.
        </Aviso>
      )}
      <h1 className="font-titulo text-[2rem] font-bold">{bote.nombre}</h1>
      <EstadoBote estado={bote.estado} />
      <p className="cifra">{euros(bote.totalRecaudado)} de {euros(bote.importeObjetivo)}</p>
      <CompartirCodigo codigo={bote.codigoInvitacion ?? ''} nombre={bote.nombre} abierto={bote.estado === 'ABIERTO'} />
    </div>
  )
}
