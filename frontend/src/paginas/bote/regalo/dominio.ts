/** "amazon.es" de https://www.amazon.es/dp/…, para nombrar la tienda si no se sabe. */
export const dominio = (url: string) => {
  try {
    return new URL(url).hostname.replace(/^www\./, '')
  } catch {
    return url
  }
}

/**
 * El nombre del producto que va en el propio enlace, para no enseñar "amazon.es" como si fuera el regalo.
 * Amazon pone el título antes de /dp/: amazon.es/Sony-WH-1000XM5-Auriculares-Inalámbricos/dp/B09… → "Sony WH 1000XM5
 * Auriculares Inalámbricos". En otras tiendas, el tramo más largo de la ruta con guiones. Sin nada así, undefined.
 */
export const nombreDesdeUrl = (url: string): string | undefined => {
  let ruta: string[]
  try {
    ruta = new URL(url).pathname.split('/').filter(Boolean).map((t) => decodeURIComponent(t))
  } catch {
    return undefined
  }
  const dp = ruta.findIndex((t) => t === 'dp' || t === 'gp')
  const candidato =
    dp > 0 ? ruta[dp - 1] : ruta.filter((t) => t.includes('-') && !/^[\w]*\d{5,}/.test(t)).sort((a, b) => b.length - a.length)[0]
  if (!candidato || !candidato.includes('-')) return undefined
  const nombre = candidato.replace(/\.html?$/, '').replace(/[-_]+/g, ' ').trim()
  if (nombre.length < 4) return undefined
  const corto = nombre.length > 80 ? `${nombre.slice(0, 79).trimEnd()}…` : nombre
  return corto.charAt(0).toUpperCase() + corto.slice(1)
}

/** Nombre de la tienda para un enlace: "Amazon" en vez de "amazon.es". */
export const tiendaDesdeUrl = (url: string) => {
  const d = dominio(url)
  if (/(^|\.)(amazon|amzn)\./.test(d)) return 'Amazon'
  const base = d.split('.').slice(-2, -1)[0] ?? d
  return base.charAt(0).toUpperCase() + base.slice(1)
}

/** Un enlace http(s) que se puede abrir. */
export const esUrl = (v: string) => {
  try {
    return ['http:', 'https:'].includes(new URL(v.trim()).protocol)
  } catch {
    return false
  }
}
