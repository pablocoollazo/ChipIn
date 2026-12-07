import { forwardRef, useId, type ReactNode, type TextareaHTMLAttributes } from 'react'

type Props = Omit<TextareaHTMLAttributes<HTMLTextAreaElement>, 'id'> & {
  etiqueta: string
  ayuda?: string
  error?: ReactNode
}

/** Como Campo, pero de varias líneas (descripción del bote, comentario de una aportación). */
export const AreaTexto = forwardRef<HTMLTextAreaElement, Props>(({ etiqueta, ayuda, error, className = '', ...area }, ref) => {
  const id = useId()
  const idNota = `${id}-nota`
  return (
    <div className={className}>
      <label htmlFor={id} className="mb-1.5 block text-[0.9375rem] font-semibold">
        {etiqueta}
      </label>
      <textarea
        ref={ref}
        id={id}
        rows={3}
        aria-invalid={error ? true : undefined}
        aria-describedby={error || ayuda ? idNota : undefined}
        className={`block min-h-24 w-full resize-y rounded-[10px] border-[1.5px] bg-superficie px-4 py-3 text-[1.0625rem] leading-relaxed text-tinta transition-[border-color,box-shadow] duration-150 hover:border-tinta focus:border-tinta focus:shadow-[0_0_0_3px_color-mix(in_srgb,var(--tinta)_14%,transparent)] focus-visible:outline-none ${
          error ? 'border-error' : 'border-borde-campo'
        }`}
        {...area}
      />
      {(error || ayuda) && (
        <p id={idNota} className={`mt-1.5 text-[0.9375rem] ${error ? 'font-medium text-error' : 'text-tinta-suave'}`}>
          {error ?? ayuda}
        </p>
      )}
    </div>
  )
})
AreaTexto.displayName = 'AreaTexto'
