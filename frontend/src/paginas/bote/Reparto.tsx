import { useState } from 'react'
import { erroresDeCampo, mensajeGeneral } from '../../api/errores'
import { usePatchGruposId } from '../../api/generated/endpoints/grupos/grupos'
import type { GrupoDTO } from '../../api/generated/model'
import { Aviso } from '../../componentes/Aviso'
import { Boton } from '../../componentes/Boton'
import { Campo } from '../../componentes/Campo'
import { euros } from '../../formato'
import { parteIgual, validarPersonas } from './partes'
import { useRefrescarBote } from './useBote'

// Cuántos sois y a cuánto tocáis (PATCH /personasPrevistas, solo quien organiza). Los demás solo lo ven.

const claseEnlaceSuave =
  'text-[0.9375rem] font-semibold text-tinta-suave underline decoration-linea underline-offset-4 hover:text-tinta hover:decoration-tinta'

export const Reparto = ({ bote, soyOrganizador }: { bote: GrupoDTO; soyOrganizador: boolean }) => {
  const cambiar = usePatchGruposId()
  const refrescar = useRefrescarBote(bote.id!)
  const [editando, setEditando] = useState(false)
  const [texto, setTexto] = useState(bote.personasPrevistas ? String(bote.personasPrevistas) : '')
  const [error, setError] = useState<string | undefined>()
  const [general, setGeneral] = useState<string | null>(null)
  const parte = parteIgual(bote)
  const editable = soyOrganizador && bote.estado !== 'COMPLETADO'

  if (!bote.personasPrevistas && !editable) return null

  const guardar = (e: React.FormEvent) => {
    e.preventDefault()
    const fallo = validarPersonas(texto) ?? (texto.trim() === '' ? 'Escribe cuántos sois.' : undefined)
    if (fallo) return setError(fallo)
    setError(undefined)
    setGeneral(null)
    cambiar.mutate(
      { id: bote.id!, data: [{ op: 'replace', path: '/personasPrevistas', value: Number(texto.trim()) }] },
      {
        onSuccess: () => setEditando(false),
        onError: (err) => {
          const c = erroresDeCampo(err)
          if (c.personasPrevistas) return setError(c.personasPrevistas)
          setGeneral(mensajeGeneral(err))
        },
        onSettled: () => refrescar(),
      },
    )
  }

  if (editando) {
    const n = Number(texto.trim())
    const vistaPrevia =
      !validarPersonas(texto) && n > 0 && bote.objetivo ? Math.ceil((bote.objetivo * 100) / n) / 100 : undefined
    return (
      <form onSubmit={guardar} noValidate className="flex flex-col gap-3">
        <Campo
          etiqueta="¿Cuántos sois?"
          inputMode="numeric"
          autoComplete="off"
          autoFocus
          value={texto}
          error={error}
          ayuda={vistaPrevia !== undefined ? `Tocáis a ${euros(vistaPrevia)} cada uno.` : 'Repartimos el objetivo entre todos.'}
          onChange={(e) => setTexto(e.target.value)}
        />
        {general && <Aviso tipo="error">{general}</Aviso>}
        <div className="flex flex-wrap gap-2">
          <Boton type="submit" tamano="compacto" cargando={cambiar.isPending} textoCargando="Guardando…">
            Guardar
          </Boton>
          <button
            type="button"
            onClick={() => setEditando(false)}
            className="h-11 rounded-[10px] px-4 font-semibold hover:bg-[color-mix(in_srgb,var(--tinta)_7%,transparent)]"
          >
            Cancelar
          </button>
        </div>
      </form>
    )
  }

  return (
    <div className="flex flex-wrap items-baseline justify-center gap-x-4 gap-y-1 xl:justify-start">
      {parte ? (
        <p className="text-[1.0625rem]">
          Sois {bote.personasPrevistas}: <span className="cifra font-semibold">{euros(parte)}</span> cada uno
        </p>
      ) : bote.personasPrevistas ? (
        <p className="text-[1.0625rem]">Sois {bote.personasPrevistas}</p>
      ) : (
        <p className="text-tinta-suave">¿Cuántos sois? Así repartimos el objetivo.</p>
      )}
      {editable && (
        <button type="button" className={claseEnlaceSuave} onClick={() => setEditando(true)}>
          {bote.personasPrevistas ? 'Cambiar' : 'Ponerlo'}
        </button>
      )}
    </div>
  )
}
