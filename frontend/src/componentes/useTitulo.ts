import { useEffect } from 'react'

/** Título de la pestaña: "<página> · Chip In". */
export const useTitulo = (pagina: string) => {
  useEffect(() => {
    document.title = `${pagina} · Chip In`
  }, [pagina])
}
