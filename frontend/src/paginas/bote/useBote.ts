import { useQueryClient } from '@tanstack/react-query'
import { useCallback } from 'react'
import { useGetGruposIdAportaciones } from '../../api/generated/endpoints/aportaciones/aportaciones'
import { useGetGruposId, useGetGruposIdMiembros } from '../../api/generated/endpoints/grupos/grupos'
import { useUsuarioId } from '../../auth/sesion'

// Datos del detalle: el bote, sus miembros y sus aportaciones. Las aportaciones van en una página de 100
// (el máximo de la API): de sobra para un bote entre amigos.

export const useBote = (id: number) => {
  const grupo = useGetGruposId(id)
  const listo = grupo.isSuccess
  const miembros = useGetGruposIdMiembros(id, { query: { enabled: listo } })
  const aportaciones = useGetGruposIdAportaciones(id, { size: 100, sort: ['-fechaCreacion'] }, { query: { enabled: listo } })
  return { grupo, miembros, aportaciones }
}

/** Vuelve a pedir todo lo del bote (y mi lista de botes, por el total y el estado) tras un cambio. */
export const useRefrescarBote = (id: number) => {
  const queryClient = useQueryClient()
  const usuarioId = useUsuarioId()
  return useCallback(
    () =>
      queryClient.invalidateQueries({
        predicate: ({ queryKey }) => {
          const k = String(queryKey[0])
          return k === `/grupos/${id}` || k.startsWith(`/grupos/${id}/`) || k === `/usuarios/${usuarioId}/grupos`
        },
      }),
    [queryClient, id, usuarioId],
  )
}

/** El `type` de un Problem Details termina en el nombre del error: …/error/aportaciones-sin-resolver. */
export const tipoError = (body: unknown) => String((body as { type?: unknown } | null)?.type ?? '').split('/').pop()
