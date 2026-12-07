/** Logotipo: un tarro pequeño con el fondo lleno de tomate y el nombre en Bricolage. */
export const Marca = ({ className = '' }: { className?: string }) => (
  <span className={`inline-flex shrink-0 items-center gap-2.5 whitespace-nowrap font-titulo text-[1.375rem] font-bold tracking-[-0.02em] ${className}`}>
    <svg viewBox="0 0 16 20" className="h-5 w-4" aria-hidden="true">
      <rect x="3" y="0.75" width="10" height="3" rx="1" className="fill-current" />
      <path
        d="M3.5 4.5v1.2C3.5 7 1.25 7.4 1.25 9.2v7.3a2.75 2.75 0 0 0 2.75 2.75h8a2.75 2.75 0 0 0 2.75-2.75V9.2c0-1.8-2.25-2.2-2.25-3.5V4.5"
        className="fill-none stroke-current"
        strokeWidth="1.75"
      />
      <path d="M2.1 12.5h11.8v4a2 2 0 0 1-2 2H4.1a2 2 0 0 1-2-2z" className="fill-tomate" />
    </svg>
    Chip In
  </span>
)
