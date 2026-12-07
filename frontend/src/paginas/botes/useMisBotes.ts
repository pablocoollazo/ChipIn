import { useInfiniteQuery } from '@tanstack/react-query'
import { getGetUsuariosIdGruposQueryKey, getUsuariosIdGrupos } from '../../api/generated/endpoints/grupos/grupos'

const TAMANO_PAGINA = 12
// Primero los abiertos: el orden alfabético del estado (ABIERTO, CERRADO, COMPLETADO) coincide con el que
// interesa; dentro de cada estado, los más nuevos.
const ORDEN = ['estado', '-fechaCreacion']

/** Mis botes, página a página. La clave cuelga de la de GET /usuarios/{id}/grupos: invalidarla los recarga. */
export const useMisBotes = (usuarioId: number) =>
  useInfiniteQuery({
    queryKey: [...getGetUsuariosIdGruposQueryKey(usuarioId, { size: TAMANO_PAGINA, sort: ORDEN }), 'paginas'],
    queryFn: ({ pageParam, signal }) =>
      getUsuariosIdGrupos(usuarioId, { page: pageParam, size: TAMANO_PAGINA, sort: ORDEN }, { signal }),
    initialPageParam: 0,
    getNextPageParam: ({ page }) => (page.number + 1 < page.totalPages ? page.number + 1 : undefined),
  })
