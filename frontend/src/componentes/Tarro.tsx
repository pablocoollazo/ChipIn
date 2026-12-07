import { useId } from 'react'

// La etiqueta va arriba, sobre el hombro: las monedas se apilan por debajo y no la tapan hasta que el
// tarro está casi lleno.
// El tarro del bote (PRODUCT.md › Brand Commitments): las aportaciones confirmadas son monedas con la
// inicial dentro, apiladas desde el fondo (el nivel del tarro son las propias monedas: más monedas, más
// lleno); las pendientes esperan sobre la tapa con borde discontinuo. Es decorativo: la cifra
// y la lista de aportaciones, en texto, son la fuente para lectores de pantalla.

type Props = {
  /**
   * Iniciales de las aportaciones confirmadas, en orden de llegada. Si no caben hasta el hombro del
   * tarro, la última moneda visible dice cuántas faltan ("+3").
   */
  confirmadas: string[]
  /** Iniciales de las pendientes, sobre la tapa (caben 4 con monedas normales). */
  pendientes: string[]
  /** Etiqueta pegada en el frontal, como la de un tarro de verdad. */
  etiqueta?: { titulo: string; nota?: string }
  /**
   * Sobre qué fondo va. Sobre el tomate (panel de acceso) las monedas son de papel; sobre el papel, de
   * tomate, que es el color de las monedas en la marca.
   */
  fondo?: 'tomate' | 'papel'
  /** Radio de las monedas en unidades del dibujo (el tarro mide 320 × 440). Más grande en tarros pequeños. */
  radio?: number
  className?: string
}

const FONDO = 428
const HOMBRO = 150
const INTERIOR = { izq: 48, der: 272 }
const TAPA_ARRIBA = 72

const CUERPO = 'M86 106v18c0 16-44 22-44 52v216q0 36 36 36h164q36 0 36-36V176c0-30-44-36-44-52v-18z'

const pasoMoneda = (r: number) => 2 * r + 4
const monedasPorFila = (r: number) => Math.max(1, Math.floor((INTERIOR.der - INTERIOR.izq) / pasoMoneda(r)))
const altoFila = (r: number) => r * 1.76

/** Cuántas monedas caben apiladas sin pasar del hombro del tarro. */
const capacidad = (r: number) => {
  const filas = Math.floor((FONDO - 8 - 2 * r - (HOMBRO + 10)) / altoFila(r)) + 1
  return Math.max(1, filas) * monedasPorFila(r)
}

/** Las iniciales que se dibujan: si no caben todas, la última moneda cuenta las que faltan. */
const visibles = (confirmadas: string[], r: number) => {
  const cabe = capacidad(r)
  if (confirmadas.length <= cabe) return confirmadas
  return [...confirmadas.slice(0, cabe - 1), `+${confirmadas.length - (cabe - 1)}`]
}

/** Monedas apiladas desde el fondo, cada fila desplazada media moneda como en un montón de verdad. */
const posiciones = (cuantas: number, r: number) => {
  const paso = pasoMoneda(r)
  const porFila = monedasPorFila(r)
  return Array.from({ length: cuantas }, (_, i) => {
    const fila = Math.floor(i / porFila)
    const enFila = Math.min(porFila, cuantas - fila * porFila)
    const inicio = 160 - (enFila * paso - 4) / 2 + r + (fila % 2 ? r / 2 : 0)
    return { x: Math.min(inicio + (i % porFila) * paso, INTERIOR.der - r), y: FONDO - 8 - r - fila * altoFila(r) }
  })
}

/** El título de la etiqueta, tan grande como quepa en ella (150 de ancho): cuanto más corto, más legible. */
const tamanoEtiqueta = (titulo: string) => Math.min(28, 148 / (Math.max(1, titulo.length) * 0.6))

export const Tarro = ({ confirmadas, pendientes, etiqueta, fondo = 'tomate', radio = 25, className = '' }: Props) => {
  const idRecorte = useId()
  const r = radio
  const monedas = visibles(confirmadas, r)
  const sobreTapa = pendientes.slice(0, Math.max(1, Math.floor(180 / (2 * r + 10))))
  const anchoTapa = sobreTapa.length * (2 * r + 10) - 10
  // Sitio por encima de la tapa para las monedas pendientes, que con monedas grandes no caben en 440.
  const arriba = sobreTapa.length ? Math.max(0, 2 * r + 8 - TAPA_ARRIBA) : 0
  const enPapel = fondo === 'papel'

  const moneda = (x: number, y: number, inicial: string, pendiente: boolean, key: string) => (
    <g key={key}>
      <circle
        cx={x}
        cy={y}
        r={r}
        className={pendiente ? 'fill-mostaza stroke-tinta' : enPapel ? 'fill-tomate stroke-tinta' : 'fill-superficie stroke-tinta'}
        strokeWidth={pendiente ? 2.5 : 2}
        strokeDasharray={pendiente ? '5 4' : undefined}
      />
      {!pendiente && (
        <circle cx={x} cy={y} r={r * 0.76} className={enPapel ? 'fill-none stroke-superficie' : 'fill-none stroke-linea'} strokeOpacity={enPapel ? 0.45 : 1} strokeWidth="1.5" />
      )}
      <text
        x={x}
        y={y}
        dy="0.35em"
        textAnchor="middle"
        className={`font-titulo font-bold ${pendiente ? 'fill-tinta' : enPapel ? 'fill-superficie' : 'fill-boton'}`}
        fontSize={r * (inicial.length > 1 ? 0.68 : 0.9)}
      >
        {inicial}
      </text>
    </g>
  )

  return (
    <svg viewBox={`0 ${-arriba} 320 ${440 + arriba}`} className={className} aria-hidden="true" focusable="false">
      <defs>
        <clipPath id={idRecorte}>
          <path d={CUERPO} />
        </clipPath>
      </defs>

      {sobreTapa.map((inicial, i) => moneda(160 - anchoTapa / 2 + r + i * (2 * r + 10), TAPA_ARRIBA - r - 6, inicial, true, `p${i}`))}

      <rect x="70" y={TAPA_ARRIBA} width="180" height="28" rx="8" className="fill-tinta" />
      <path d={CUERPO} className={enPapel ? 'fill-tomate' : 'fill-superficie'} fillOpacity={enPapel ? 0.1 : 0.28} />
      <g clipPath={`url(#${CSS.escape(idRecorte)})`}>
        {posiciones(monedas.length, r).map(({ x, y }, i) => moneda(x, y, monedas[i], false, `c${i}`))}
      </g>
      <path d={CUERPO} className="fill-none stroke-tinta" strokeWidth="6" strokeLinejoin="round" />
      <path d="M62 196v150" className="stroke-superficie" strokeOpacity="0.6" strokeWidth="6" strokeLinecap="round" />

      {etiqueta && (
        <g>
          <rect x="88" y={etiqueta.nota ? 182 : 166} width="164" height={etiqueta.nota ? 70 : 46} rx="6" className="fill-superficie stroke-tinta" strokeWidth="2" />
          <text
            x="170"
            y={etiqueta.nota ? 212 : 189}
            dy="0.35em"
            textAnchor="middle"
            className="fill-tinta font-titulo font-bold"
            fontSize={tamanoEtiqueta(etiqueta.titulo)}
          >
            {etiqueta.titulo}
          </text>
          {etiqueta.nota && (
            <text x="170" y="238" textAnchor="middle" className="fill-tinta-suave font-sans font-semibold" fontSize="14" letterSpacing="1.5">
              {etiqueta.nota}
            </text>
          )}
        </g>
      )}
    </svg>
  )
}
