import { forwardRef, useId, useState, type InputHTMLAttributes, type ReactNode } from 'react'

type Props = Omit<InputHTMLAttributes<HTMLInputElement>, 'id'> & {
  etiqueta: string
  /** Ayuda bajo el campo; el error la sustituye mientras exista. */
  ayuda?: string
  error?: ReactNode
  /** Unidad pegada al final del campo, como "€". */
  sufijo?: string
}

/** Campo de formulario: etiqueta, input, ayuda y error junto al campo, enlazados con aria-describedby. */
export const Campo = forwardRef<HTMLInputElement, Props>(({ etiqueta, ayuda, error, sufijo, type, className = '', ...input }, ref) => {
  const id = useId()
  const [visible, setVisible] = useState(false)
  const esPassword = type === 'password'
  const idNota = `${id}-nota`

  return (
    <div className={className}>
      <label htmlFor={id} className="mb-1.5 block text-[0.9375rem] font-semibold">
        {etiqueta}
      </label>
      <div className="relative">
        <input
          ref={ref}
          id={id}
          type={esPassword && visible ? 'text' : type}
          aria-invalid={error ? true : undefined}
          aria-describedby={error || ayuda ? idNota : undefined}
          className={`h-13 w-full rounded-[10px] border-[1.5px] bg-superficie px-4 text-[1.0625rem] text-tinta transition-[border-color,box-shadow] duration-150 placeholder:text-tinta-suave hover:border-tinta focus:border-tinta focus:shadow-[0_0_0_3px_color-mix(in_srgb,var(--tinta)_14%,transparent)] focus-visible:outline-none ${
            error ? 'border-error' : 'border-borde-campo'
          } ${esPassword ? 'pr-24' : ''} ${sufijo ? 'pr-11' : ''}`}
          {...input}
        />
        {sufijo && (
          <span aria-hidden="true" className="pointer-events-none absolute inset-y-0 right-4 flex items-center text-[1.0625rem] text-tinta-suave">
            {sufijo}
          </span>
        )}
        {esPassword && (
          <button
            type="button"
            onClick={() => setVisible((v) => !v)}
            aria-label={visible ? 'Ocultar contraseña' : 'Mostrar contraseña'}
            aria-controls={id}
            className="absolute inset-y-1 right-1 rounded-[7px] px-3 text-[0.9375rem] font-semibold text-tinta-suave transition-colors duration-150 hover:bg-fondo hover:text-tinta"
          >
            {visible ? 'Ocultar' : 'Mostrar'}
          </button>
        )}
      </div>
      {(error || ayuda) && (
        <p id={idNota} className={`mt-1.5 text-[0.9375rem] ${error ? 'font-medium text-error' : 'text-tinta-suave'}`}>
          {error ?? ayuda}
        </p>
      )}
    </div>
  )
})
Campo.displayName = 'Campo'
