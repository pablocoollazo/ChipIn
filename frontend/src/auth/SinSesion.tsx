import { Navigate, Outlet, useLocation } from 'react-router'
import { leerEstadoAcceso, rutaDestino } from './destino'
import { useUsuarioId } from './sesion'

/**
 * /entrar y /registro: con sesión no pintan nada y llevan al destino. Por eso, tras un login correcto
 * (el mutator guarda los tokens) basta con esperar: este guard hace la navegación.
 */
export const SinSesion = () => {
  const usuarioId = useUsuarioId()
  const { state } = useLocation()
  if (usuarioId !== null) return <Navigate to={rutaDestino(leerEstadoAcceso(state))} replace />
  return <Outlet />
}
