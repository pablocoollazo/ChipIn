import { useLayoutEffect, useRef, useState } from 'react'
import type { HistorialPrecioDTO } from '../../../api/generated/model'
import { euros, fechaCorta } from '../../../formato'

// Historial de precios del regalo: una sola serie, así que sin leyenda (el título la nombra). Línea
// escalonada, porque el precio se queda igual hasta el siguiente cambio; un punto en cada cambio; el último,
// con su valor. Si hay alerta, su umbral como línea de referencia. Al pasar el ratón (o el dedo), una guía
// vertical y el precio de ese momento. Debajo, la misma información en tabla para quien no ve la gráfica.

const ALTO = 168
const M = { arriba: 14, abajo: 28, izq: 56, der: 70 }

type Punto = { t: number; precio: number }

/** Tres marcas "redondas" en el eje de precios. */
const marcas = (min: number, max: number) => {
  const paso = [1, 2, 5, 10, 20, 25, 50, 100, 200, 500, 1000].find((p) => (max - min) / p <= 3) ?? 1000
  const desde = Math.floor(min / paso) * paso
  return { desde, hasta: Math.ceil(max / paso) * paso, paso }
}

const useAncho = () => {
  const ref = useRef<HTMLDivElement>(null)
  const [ancho, setAncho] = useState(0)
  useLayoutEffect(() => {
    if (!ref.current) return
    const o = new ResizeObserver(([e]) => setAncho(e.contentRect.width))
    o.observe(ref.current)
    return () => o.disconnect()
  }, [])
  return { ref, ancho }
}

export const GraficaPrecios = ({ historial, umbral }: { historial: HistorialPrecioDTO[]; umbral?: number }) => {
  const { ref, ancho } = useAncho()
  const [activo, setActivo] = useState<number | null>(null)
  // "Hoy", fijado al montar: el último escalón se alarga hasta aquí.
  const [ahora] = useState(() => Date.now())
  const puntos: Punto[] = historial
    .filter((h) => h.precio !== undefined && h.fecha)
    .map((h) => ({ t: new Date(h.fecha!).getTime(), precio: h.precio! }))
    .sort((a, b) => a.t - b.t)

  if (puntos.length < 2) {
    return puntos.length === 1 ? (
      <p className="text-[0.9375rem] text-tinta-suave">Aún no ha cambiado de precio desde el {fechaCorta(new Date(puntos[0].t))}.</p>
    ) : null
  }

  const primero = puntos[0]
  const ultimo = puntos[puntos.length - 1]
  const t0 = primero.t
  const t1 = Math.max(ahora, ultimo.t)
  const valores = [...puntos.map((p) => p.precio), ...(umbral ? [umbral] : [])]
  const { desde, hasta, paso } = marcas(Math.min(...valores), Math.max(...valores))
  const w = Math.max(ancho, 200)
  const x = (t: number) => M.izq + ((t - t0) / (t1 - t0 || 1)) * (w - M.izq - M.der)
  const y = (p: number) => M.arriba + (1 - (p - desde) / (hasta - desde || 1)) * (ALTO - M.arriba - M.abajo)

  // Escalones: horizontal hasta el siguiente cambio y luego vertical; el último se alarga hasta hoy.
  let d = `M${x(primero.t)},${y(primero.precio)}`
  for (let i = 1; i < puntos.length; i++) d += `H${x(puntos[i].t)}V${y(puntos[i].precio)}`
  d += `H${x(t1)}`

  const lineasEje: number[] = []
  for (let v = desde; v <= hasta + 1e-9; v += paso) lineasEje.push(v)

  const mover = (clienteX: number, caja: DOMRect) => {
    const px = clienteX - caja.left
    let cerca = 0
    puntos.forEach((p, i) => {
      if (Math.abs(x(p.t) - px) < Math.abs(x(puntos[cerca].t) - px)) cerca = i
    })
    setActivo(cerca)
  }

  const resumen = `Precio del regalo: de ${euros(primero.precio)} el ${fechaCorta(new Date(primero.t))} a ${euros(ultimo.precio)} el ${fechaCorta(new Date(ultimo.t))}.`
  const p = activo !== null ? puntos[activo] : null

  return (
    <figure className="m-0">
      <figcaption className="text-[0.9375rem] font-semibold">Cómo ha ido el precio</figcaption>
      <div ref={ref} className="relative mt-2">
        {ancho > 0 && (
          <svg
            width={w}
            height={ALTO}
            role="img"
            aria-label={resumen}
            className="block touch-pan-y overflow-visible"
            onPointerMove={(e) => mover(e.clientX, e.currentTarget.getBoundingClientRect())}
            onPointerDown={(e) => mover(e.clientX, e.currentTarget.getBoundingClientRect())}
            onPointerLeave={() => setActivo(null)}
          >
            {lineasEje.map((v) => (
              <g key={v}>
                <line x1={M.izq} x2={w - M.der} y1={y(v)} y2={y(v)} className="stroke-linea" strokeWidth="1" />
                <text x={M.izq - 8} y={y(v)} dy="0.32em" textAnchor="end" className="cifra fill-tinta-suave text-[13px]">
                  {euros(v)}
                </text>
              </g>
            ))}
            <text x={M.izq} y={ALTO - 6} className="fill-tinta-suave text-[13px]">
              {fechaCorta(new Date(t0))}
            </text>
            <text x={w - M.der} y={ALTO - 6} textAnchor="end" className="fill-tinta-suave text-[13px]">
              hoy
            </text>

            {umbral !== undefined && (
              <g>
                <line x1={M.izq} x2={w - M.der} y1={y(umbral)} y2={y(umbral)} className="stroke-tinta" strokeWidth="1" />
                <text x={w - M.der + 6} y={y(umbral)} dy="0.32em" className="fill-tinta text-[13px] font-semibold">
                  Tu alerta
                </text>
              </g>
            )}

            <path d={d} fill="none" className="stroke-serie" strokeWidth="2" strokeLinejoin="round" strokeLinecap="round" />
            {puntos.map((pt, i) => (
              <circle key={i} cx={x(pt.t)} cy={y(pt.precio)} r="4" className="fill-serie stroke-superficie" strokeWidth="2" />
            ))}
            <text x={x(t1) + 6} y={y(ultimo.precio)} dy="0.32em" className="cifra fill-tinta text-[14px] font-bold">
              {euros(ultimo.precio)}
            </text>

            {p && (
              <g aria-hidden="true">
                <line x1={x(p.t)} x2={x(p.t)} y1={M.arriba} y2={ALTO - M.abajo} className="stroke-tinta-suave" strokeWidth="1" />
                <circle cx={x(p.t)} cy={y(p.precio)} r="6" className="fill-serie stroke-superficie" strokeWidth="2" />
              </g>
            )}
            {/* Zona de puntero más grande que las marcas. */}
            <rect x={M.izq} y={0} width={w - M.izq - M.der} height={ALTO} fill="transparent" />
          </svg>
        )}
        {p && (
          <div
            aria-hidden="true"
            className="pointer-events-none absolute top-0 z-10 -translate-x-1/2 rounded-lg border border-linea bg-superficie px-2.5 py-1.5 text-[0.8125rem] whitespace-nowrap shadow-[0_6px_18px_-8px_rgba(31,27,22,0.35)]"
            style={{ left: Math.min(Math.max(x(p.t), 60), w - 60) }}
          >
            <span className="cifra font-bold">{euros(p.precio)}</span>{' '}
            <span className="text-tinta-suave">· {fechaCorta(new Date(p.t))}</span>
          </div>
        )}
      </div>
      <details className="mt-2 text-[0.875rem]">
        <summary className="cursor-pointer text-tinta-suave hover:text-tinta">Ver los precios en tabla</summary>
        <table className="mt-2 w-full text-left">
          <thead>
            <tr className="text-tinta-suave">
              <th scope="col" className="py-1 font-semibold">Fecha</th>
              <th scope="col" className="py-1 text-right font-semibold">Precio</th>
            </tr>
          </thead>
          <tbody>
            {[...puntos].reverse().map((pt) => (
              <tr key={pt.t} className="border-t border-linea">
                <td className="py-1">{fechaCorta(new Date(pt.t))}</td>
                <td className="cifra py-1 text-right">{euros(pt.precio)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </details>
    </figure>
  )
}
