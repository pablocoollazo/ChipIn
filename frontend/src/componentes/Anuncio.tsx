/**
 * Región aria-live invisible: el lector de pantalla lee lo que se escribe en ella. El espacio duro alterno
 * cambia el contenido aunque el texto se repita (dos 401 seguidos), para que se anuncie otra vez.
 */
export const Anuncio = ({ texto, vez }: { texto: string; vez: number }) => (
  <p className="sr-only" aria-live="polite" aria-atomic="true">
    {texto ? texto + (vez % 2 ? ' ' : '') : ''}
  </p>
)
