import { useEffect, type CSSProperties, type ReactNode } from 'react'
import { Marca } from '../../componentes/Marca'
import { Tarro } from '../../componentes/Tarro'

// Marco común de /entrar y /registro.
// Escritorio: formulario y panel tomate a partes iguales; el panel lleva un bote de ejemplo (o la invitación)
// en una sola columna centrada en vertical: texto arriba, tarro grande debajo.
// Móvil: el formulario manda; arriba, una franja tomate con la marca y un tarro pequeño sobre el título.
// En el DOM el formulario va primero (el h1 antes que el h2 del panel); el panel se coloca a la izquierda con order.

const TOMATE_PANEL = '#e4572e' // = --tomate claro; el panel lo usa también en oscuro (ver .sobre-tomate)

/** La barra del navegador móvil, del color de la franja mientras se está en estas pantallas. */
const useColorBarra = () => {
  useEffect(() => {
    const metas = [...document.querySelectorAll<HTMLMetaElement>('meta[name="theme-color"]')]
    const antes = metas.map((m) => m.content)
    metas.forEach((m) => (m.content = TOMATE_PANEL))
    return () => metas.forEach((m, i) => (m.content = antes[i]))
  }, [])
}

/** El código, lo más grande posible sin salirse del panel (mide la mitad de la ventana menos el margen). */
const tamanoCodigo = (codigo: string): CSSProperties => ({
  fontSize: `min(4.5rem, calc((50vw - 7rem) / ${(codigo.length * 0.72).toFixed(2)}))`,
})

const Panel = ({ invitacion }: { invitacion: string | null }) => (
  <aside
    aria-label={invitacion ? 'Tu invitación' : 'Qué es Chip In'}
    className="sobre-tomate hidden overflow-hidden lg:sticky lg:top-0 lg:order-first lg:flex lg:h-dvh lg:flex-col lg:px-14 lg:py-9"
  >
    {/* La marca va en el flujo y no encima: así nunca choca con el bloque, por baja que sea la ventana. */}
    <Marca className="shrink-0" />
    {/* Una sola columna centrada en vertical: el texto arriba y el tarro debajo, que es el protagonista.
        El tarro crece con el alto de la ventana (lo que deja libre el texto) sin pasar de 38rem. */}
    <div className="flex min-h-0 flex-1 flex-col items-start justify-center gap-8 py-6">
      <div className="max-w-[23rem]">
        {invitacion ? (
          <>
            <h2 className="text-[1.625rem] leading-tight font-semibold">Te han invitado a un bote</h2>
            <p className="cifra mt-2 leading-none font-extrabold tracking-[0.01em] whitespace-nowrap" style={tamanoCodigo(invitacion)}>
              {invitacion}
            </p>
            <p className="mt-5 text-[1.0625rem]">Con tu cuenta podrás ver cuánto lleva y quién ha puesto ya.</p>
          </>
        ) : (
          <>
            {/* En HTML y no dentro del dibujo: tiene que leerse desde el fondo del aula. */}
            <p className="mb-3 inline-block rounded-full border-[1.5px] border-tinta px-3 py-0.5 text-[0.875rem] font-semibold tracking-[0.14em] uppercase">
              Ejemplo
            </p>
            <h2 className="text-[1.625rem] leading-tight font-semibold">Así se llena un bote</h2>
            <p className="cifra mt-2 leading-none font-extrabold tracking-[-0.03em] whitespace-nowrap">
              <span className="text-[4rem]">74 €</span>
              <span className="ml-2.5 text-[2rem] font-semibold tracking-[-0.02em]">de 120 €</span>
            </p>
            <p className="mt-5 text-[1.0625rem]">
              Cada uno pone su parte y quien organiza la confirma. Las monedas de la tapa aún esperan.
            </p>
          </>
        )}
      </div>
      <Tarro
        className="h-[clamp(9rem,calc(100dvh-26rem),38rem)] w-auto shrink-0"
        // 14 monedas llegan a algo más de la mitad del tarro, como 74 € de 120 €.
        confirmadas={invitacion ? [] : ['A', 'J', 'P', 'S', 'L', 'C', 'R', 'E', 'N', 'T', 'B', 'I', 'V', 'O']}
        pendientes={invitacion ? [] : ['M', 'D']}
        etiqueta={invitacion ? { titulo: 'Te esperan' } : { titulo: 'Cumple Ana' }}
      />
    </div>
  </aside>
)

export const MarcoAcceso = ({ invitacion, children }: { invitacion: string | null; children: ReactNode }) => {
  useColorBarra()
  return (
    <div className="min-h-dvh lg:grid lg:grid-cols-2">
      <main className="flex flex-col lg:min-h-dvh">
        <header className="sobre-tomate flex h-14 shrink-0 items-center px-5 sm:px-8 lg:hidden">
          <Marca className="text-[1.25rem]" />
        </header>
        <div className="flex flex-1 px-5 pt-6 pb-10 sm:px-8 sm:pt-12 lg:items-center lg:px-16 lg:py-12 xl:px-24">
          <div className="w-full max-w-[26rem] max-lg:mx-auto">
            {invitacion ? (
              // En móvil no hay panel: la invitación se dice aquí, junto a un tarro vacío que espera.
              <div className="mb-5 flex items-center gap-4 lg:hidden">
                <Tarro className="h-[4.75rem] w-auto shrink-0" fondo="papel" confirmadas={[]} pendientes={[]} />
                <div className="min-w-0">
                  <p className="font-titulo text-[1.0625rem] leading-tight font-semibold">Te han invitado a un bote</p>
                  <p className="cifra mt-1 text-[1.75rem] leading-none font-extrabold tracking-[0.01em] break-all">
                    {invitacion}
                  </p>
                </div>
              </div>
            ) : (
              <Tarro
                className="mb-4 h-[clamp(4.75rem,13vh,7rem)] w-auto lg:hidden"
                fondo="papel"
                radio={46}
                confirmadas={['A', 'J']}
                pendientes={['M']}
              />
            )}
            {children}
          </div>
        </div>
      </main>
      <Panel invitacion={invitacion} />
    </div>
  )
}

/** Enlace de texto del marco: subrayado tomate, que pasa a tinta al pasar por encima. */
export const claseEnlace =
  'font-semibold text-tinta underline decoration-tomate decoration-2 underline-offset-4 transition-colors duration-150 hover:decoration-tinta'
