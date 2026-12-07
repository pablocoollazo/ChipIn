import { Navigate, Outlet, useLocation } from 'react-router'
import { useUsuarioId } from './sesion'

/**
 * Rutas que necesitan sesión. Sin ella (o al cerrarse, también si el refresh token caduca) manda a /entrar,
 * guardando a dónde iba para volver después del login (p. ej. un enlace a /unirse compartido por WhatsApp).
 */
export const RequiereSesion = () => {
  const usuarioId = useUsuarioId()
  const location = useLocation()
  if (usuarioId === null) return <Navigate to="/entrar" replace state={{ desde: location }} />
  return <Outlet />
}
