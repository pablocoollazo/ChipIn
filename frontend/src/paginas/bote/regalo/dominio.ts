/** "amazon.es" de https://www.amazon.es/dp/…, para nombrar la tienda si no se sabe. */
export const dominio = (url: string) => {
  try {
    return new URL(url).hostname.replace(/^www\./, '')
  } catch {
    return url
  }
}
