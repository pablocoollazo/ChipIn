import { createBrowserRouter, Navigate } from 'react-router'
import { RequiereSesion } from './auth/RequiereSesion'
import { SinSesion } from './auth/SinSesion'
import { Cuenta } from './paginas/cuenta/Cuenta'
import { Bote } from './paginas/bote/Bote'
import { MarcoApp } from './paginas/app/MarcoApp'
import { Botes } from './paginas/botes/Botes'
import { NuevoBote } from './paginas/botes/NuevoBote'
import { Unirse } from './paginas/botes/Unirse'
import { Entrar } from './paginas/acceso/Entrar'
import { Registro } from './paginas/acceso/Registro'
import { NoEncontrada } from './paginas/NoEncontrada'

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
      {
        element: <MarcoApp />,
        children: [
          { path: '/botes', element: <Botes /> },
          { path: '/botes/nuevo', element: <NuevoBote /> },
          { path: '/botes/:id', element: <Bote /> },
          { path: '/unirse', element: <Unirse /> },
          { path: '/cuenta', element: <Cuenta /> },
        ],
      },
    ],
  },
  { path: '*', element: <NoEncontrada /> },
])
