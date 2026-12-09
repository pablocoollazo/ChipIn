import { Navigate, Outlet, useLocation } from 'react-router'
import { sesion, useUsuarioId } from './sesion'

/**
 * Rutas que necesitan sesión. Sin ella (o al cerrarse, también si el refresh token caduca) manda a /entrar,
 * guardando a dónde iba para volver después del login (salvo si la cerró el usuario: quien entre después empieza
 * en sus botes, no en la página del anterior). Un enlace de invitación (/unirse) va a /registro:
 * quien lo recibe por WhatsApp casi nunca tiene cuenta todavía (y desde ahí puede ir a Entrar).
 */
export const RequiereSesion = () => {
  const usuarioId = useUsuarioId()
  const location = useLocation()
  if (usuarioId === null) {
    const destino = location.pathname === '/unirse' ? '/registro' : '/entrar'
    return <Navigate to={destino} replace state={sesion.cerradaAPeticion() ? undefined : { desde: location }} />
  }
  return <Outlet />
}
