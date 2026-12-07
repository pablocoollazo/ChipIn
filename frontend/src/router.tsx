import { createBrowserRouter, Navigate } from 'react-router'
import { RequiereSesion } from './auth/RequiereSesion'
import { Bote } from './paginas/Bote'
import { Botes } from './paginas/Botes'
import { Entrar } from './paginas/Entrar'
import { NoEncontrada } from './paginas/NoEncontrada'
import { Registro } from './paginas/Registro'
import { Unirse } from './paginas/Unirse'

// Rutas del frontend en español. No pueden coincidir con los prefijos de la API
// (/usuarios, /grupos, /miembros, /tokens, /refresh-tokens), que el proxy de Vite manda al backend.
export const router = createBrowserRouter([
  { path: '/', element: <Navigate to="/botes" replace /> },
  { path: '/entrar', element: <Entrar /> },
  { path: '/registro', element: <Registro /> },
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
