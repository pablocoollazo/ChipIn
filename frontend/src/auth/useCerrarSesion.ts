import { useQueryClient } from '@tanstack/react-query'
import { useNavigate } from 'react-router'
import { useDeleteRefreshTokens } from '../api/generated/endpoints/autenticación/autenticación'
import { sesion } from './sesion'

/**
 * Logout: revoca el refresh token en el servidor (DELETE /refresh-tokens) y olvida la sesión aquí.
 * La sesión se cierra aunque la revocación falle (sin red, por ejemplo): el usuario ha pedido salir.
 * Va a /entrar sin recordar la página en la que estaba: quien entre después empieza en sus botes, no en la del
 * anterior (RequiereSesion solo la recuerda cuando la sesión se pierde sin pedirlo, al caducar).
 */
export const useCerrarSesion = () => {
  const queryClient = useQueryClient()
  const { mutate, isPending } = useDeleteRefreshTokens()
  const navigate = useNavigate()

  const cerrarSesion = () => {
    const refresh = sesion.tokens()?.refresh
    const terminar = () => {
      sesion.cerrar()
      queryClient.clear()
      navigate('/entrar', { replace: true })
    }
    if (!refresh) return terminar()
    mutate({ headers: { 'Refresh-Token': refresh } }, { onSettled: terminar })
  }

  return { cerrarSesion, cerrando: isPending }
}
