import { useGetUsuariosId } from '../api/generated/endpoints/usuarios/usuarios'
import { useUsuarioId } from './sesion'

/** Nombre del usuario con sesión (GET /usuarios/{id}); se comparte en caché con las pantallas que lo usen. */
export const useNombreUsuario = () => {
  const usuarioId = useUsuarioId()
  return useGetUsuariosId(usuarioId ?? 0, { query: { enabled: usuarioId !== null, staleTime: 5 * 60_000 } }).data?.nombre
}
