import { useQueryClient } from '@tanstack/react-query'
import { useDeleteRefreshTokens } from '../api/generated/endpoints/autenticación/autenticación'
import { sesion } from './sesion'

/**
 * Logout: revoca el refresh token en el servidor (DELETE /refresh-tokens) y olvida la sesión aquí.
 * La sesión se cierra aunque la revocación falle (sin red, por ejemplo): el usuario ha pedido salir.
 * Se cierra "a petición": RequiereSesion manda a /entrar sin recordar la página en la que estaba, así quien entre
 * después empieza en sus botes y no en la del anterior.
 */
export const useCerrarSesion = () => {
  const queryClient = useQueryClient()
  const { mutate, isPending } = useDeleteRefreshTokens()

  const cerrarSesion = () => {
    const refresh = sesion.tokens()?.refresh
    const terminar = () => {
      sesion.cerrar(true)
      queryClient.clear()
    }
    if (!refresh) return terminar()
    mutate({ headers: { 'Refresh-Token': refresh } }, { onSettled: terminar })
  }

  return { cerrarSesion, cerrando: isPending }
}
