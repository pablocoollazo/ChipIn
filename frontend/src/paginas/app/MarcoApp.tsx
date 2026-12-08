import { useEffect, useRef, useState } from 'react'
import { Link, NavLink, Outlet, ScrollRestoration } from 'react-router'
import { useCerrarSesion } from '../../auth/useCerrarSesion'
import { useNombreUsuario } from '../../auth/useNombreUsuario'
import { claseBoton } from '../../componentes/claseBoton'
import { Marca } from '../../componentes/Marca'

// Marco de las pantallas con sesión (PRODUCT.md › Operating Context).
// Escritorio: barra lateral fija con la marca, "Crear bote", la navegación y la cuenta abajo.
// Móvil: barra superior con la marca y el menú de la cuenta; las acciones van en cada pantalla.

const claseNav = ({ isActive }: { isActive: boolean }) =>
  `flex h-11 items-center rounded-[10px] px-3 text-[0.9375rem] transition-colors duration-150 ${
    isActive
      ? 'bg-[color-mix(in_srgb,var(--tomate)_14%,transparent)] font-semibold text-tinta'
      : 'text-tinta-suave hover:bg-[color-mix(in_srgb,var(--tinta)_6%,transparent)] hover:text-tinta'
  }`

/** Menú de la cuenta en móvil: se abre con el botón y se cierra con Escape, al tocar fuera o al salir. */
const MenuCuenta = ({ nombre }: { nombre?: string }) => {
  const [abierto, setAbierto] = useState(false)
  const caja = useRef<HTMLDivElement>(null)
  const { cerrarSesion, cerrando } = useCerrarSesion()

  useEffect(() => {
    if (!abierto) return
    const fuera = (e: PointerEvent) => !caja.current?.contains(e.target as Node) && setAbierto(false)
    const tecla = (e: KeyboardEvent) => e.key === 'Escape' && setAbierto(false)
    document.addEventListener('pointerdown', fuera)
    document.addEventListener('keydown', tecla)
    return () => {
      document.removeEventListener('pointerdown', fuera)
      document.removeEventListener('keydown', tecla)
    }
  }, [abierto])

  return (
    <div ref={caja} className="relative">
      <button
        type="button"
        aria-expanded={abierto}
        aria-controls="menu-cuenta"
        aria-label="Tu cuenta"
        onClick={() => setAbierto((a) => !a)}
        className="grid size-11 place-items-center rounded-full"
      >
        <span className="grid size-9 place-items-center rounded-full bg-tomate font-titulo text-[1.0625rem] font-bold text-[#1f1b16]">
          {nombre?.charAt(0).toUpperCase() ?? ''}
        </span>
      </button>
      {abierto && (
        <div
          id="menu-cuenta"
          className="absolute top-full right-0 z-20 mt-1 w-60 rounded-xl border border-linea bg-superficie p-2 shadow-[0_10px_30px_-12px_rgba(31,27,22,0.35)]"
        >
          <p className="truncate px-3 pt-2 pb-3 font-semibold">{nombre}</p>
          <Link
            to="/cuenta"
            onClick={() => setAbierto(false)}
            className="flex h-11 w-full items-center rounded-lg px-3 text-tinta-suave hover:bg-[color-mix(in_srgb,var(--tinta)_6%,transparent)] hover:text-tinta"
          >
            Mi cuenta
          </Link>
          <button
            type="button"
            onClick={cerrarSesion}
            disabled={cerrando}
            className="flex h-11 w-full items-center rounded-lg px-3 text-left text-tinta-suave hover:bg-[color-mix(in_srgb,var(--tinta)_6%,transparent)] hover:text-tinta"
          >
            {cerrando ? 'Cerrando sesión…' : 'Cerrar sesión'}
          </button>
        </div>
      )}
    </div>
  )
}

export const MarcoApp = () => {
  const nombre = useNombreUsuario()
  const { cerrarSesion, cerrando } = useCerrarSesion()

  return (
    <div className="min-h-dvh lg:grid lg:grid-cols-[16.5rem_minmax(0,1fr)]">
      {/* Cada pantalla nueva empieza arriba; al volver atrás, donde se dejó */}
      <ScrollRestoration />
      <a
        href="#contenido"
        className="sr-only z-30 rounded-lg bg-superficie px-4 py-3 font-semibold focus:not-sr-only focus:fixed focus:top-3 focus:left-3"
      >
        Saltar al contenido
      </a>

      <aside className="hidden border-r border-linea bg-superficie lg:sticky lg:top-0 lg:flex lg:h-dvh lg:flex-col lg:px-5 lg:py-7">
        <Link to="/botes" aria-label="Chip In: mis botes" className="self-start rounded-md px-1">
          <Marca />
        </Link>
        <Link to="/botes/nuevo" className={`${claseBoton('principal', 'compacto')} mt-8 w-full`}>
          Crear bote
        </Link>
        <nav aria-label="Principal" className="mt-6 flex flex-col gap-1">
          <NavLink to="/botes" end className={claseNav}>
            Mis botes
          </NavLink>
          <NavLink to="/unirse" className={claseNav}>
            Unirme con código
          </NavLink>
          <NavLink to="/cuenta" className={claseNav}>
            Mi cuenta
          </NavLink>
        </nav>
        <div className="mt-auto border-t border-linea px-1 pt-5">
          <p className="truncate font-semibold">{nombre ?? ' '}</p>
          <button
            type="button"
            onClick={cerrarSesion}
            disabled={cerrando}
            className="mt-1 text-[0.9375rem] text-tinta-suave underline decoration-linea underline-offset-4 hover:text-tinta hover:decoration-tinta"
          >
            {cerrando ? 'Cerrando sesión…' : 'Cerrar sesión'}
          </button>
        </div>
      </aside>

      <div className="flex min-h-dvh min-w-0 flex-col">
        <header className="sticky top-0 z-10 flex h-14 shrink-0 items-center justify-between border-b border-linea bg-fondo/95 pr-2 pl-5 backdrop-blur-sm sm:pl-8 lg:hidden">
          <Link to="/botes" aria-label="Chip In: mis botes">
            <Marca className="text-[1.25rem]" />
          </Link>
          <MenuCuenta nombre={nombre} />
        </header>
        <main id="contenido" tabIndex={-1} className="flex-1 px-5 pt-6 pb-12 outline-none sm:px-8 lg:px-12 lg:pt-11">
          <Outlet />
        </main>
      </div>
    </div>
  )
}
