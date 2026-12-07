import { useQueryClient } from '@tanstack/react-query'
import { useDeleteRefreshTokens } from '../api/generated/endpoints/autenticación/autenticación'
import { sesion } from './sesion'

/**
 * Logout: revoca el refresh token en el servidor (DELETE /refresh-tokens) y olvida la sesión aquí.
 * La sesión se cierra aunque la revocación falle (sin red, por ejemplo): el usuario ha pedido salir.
 */
export const useCerrarSesion = () => {
  const queryClient = useQueryClient()
  const { mutate, isPending } = useDeleteRefreshTokens()

  const cerrarSesion = () => {
    const refresh = sesion.tokens()?.refresh
    const terminar = () => {
      sesion.cerrar()
      queryClient.clear()
    }
    if (!refresh) return terminar()
    mutate({ headers: { 'Refresh-Token': refresh } }, { onSettled: terminar })
  }

  return { cerrarSesion, cerrando: isPending }
}
