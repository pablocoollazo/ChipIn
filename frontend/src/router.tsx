import { createBrowserRouter, Navigate } from 'react-router'
import { RequiereSesion } from './auth/RequiereSesion'
import { SinSesion } from './auth/SinSesion'
import { Bote } from './paginas/Bote'
import { Botes } from './paginas/Botes'
import { Entrar } from './paginas/acceso/Entrar'
import { Registro } from './paginas/acceso/Registro'
import { NoEncontrada } from './paginas/NoEncontrada'
import { Unirse } from './paginas/Unirse'

// Rutas del frontend en español. No pueden coincidir con los prefijos de la API
// (/usuarios, /grupos, /miembros, /tokens, /refresh-tokens), que el proxy de Vite manda al backend.
export const router = createBrowserRouter([
  { path: '/', element: <Navigate to="/botes" replace /> },
  {
    element: <SinSesion />,
    children: [
      { path: '/entrar', element: <Entrar /> },
      { path: '/registro', element: <Registro /> },
    ],
  },
  {
    element: <RequiereSesion />,
    children: [
      { path: '/botes', element: <Botes /> },
      { path: '/botes/:id', element: <Bote /> },
      { path: '/unirse', element: <Unirse /> },
    ],
  },
  { path: '*', element: <NoEncontrada /> },
])
