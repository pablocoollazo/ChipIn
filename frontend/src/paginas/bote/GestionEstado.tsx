import { useState } from 'react'
import { ApiError } from '../../api/cliente'
import { mensajeGeneral } from '../../api/errores'
import { usePatchGruposId } from '../../api/generated/endpoints/grupos/grupos'
import type { GrupoDTO, GrupoDTOEstado } from '../../api/generated/model'
import { Anuncio } from '../../componentes/Anuncio'
import { Aviso } from '../../componentes/Aviso'
import { Boton } from '../../componentes/Boton'
import { Confirmacion } from '../../componentes/Confirmacion'
import { tipoError, useRefrescarBote } from './useBote'

// Solo quien organiza. El estado solo avanza (ABIERTO → CERRADO → COMPLETADO) y nada lo cambia solo, ni
// siquiera llegar al objetivo. Para completar no puede quedar ninguna aportación sin resolver: se avisa antes
// de intentarlo, y si la API responde 409 se explica igual.

const PASOS: Partial<Record<GrupoDTOEstado, { siguiente: GrupoDTOEstado; boton: string; pregunta: string; detalle: string; hecho: string }>> = {
  ABIERTO: {
    siguiente: 'CERRADO',
    boton: 'Cerrar el bote',
    pregunta: '¿Cerrar el bote?',
    detalle: 'Nadie más podrá unirse ni apuntar aportaciones. Las que ya hay se pueden seguir confirmando. No se puede volver a abrir.',
    hecho: 'Bote cerrado.',
  },
  CERRADO: {
    siguiente: 'COMPLETADO',
    boton: 'Dar el bote por completado',
    pregunta: '¿Dar el bote por completado?',
    detalle: 'Es el último paso: después no se podrá cambiar nada.',
    hecho: 'Bote completado.',
  },
}

const AHORA: Record<GrupoDTOEstado, string> = {
  ABIERTO: 'Abierto: se puede unir gente y apuntar aportaciones.',
  CERRADO: 'Cerrado: ya no entra nadie ni se apuntan aportaciones nuevas, pero puedes confirmar las que quedan.',
  COMPLETADO: 'Completado: el bote está cerrado del todo y ya no se puede cambiar.',
}

export const GestionEstado = ({ bote, sinResolver }: { bote: GrupoDTO; sinResolver: number }) => {
  const estado = bote.estado ?? 'ABIERTO'
  const paso = PASOS[estado]
  const cambiar = usePatchGruposId()
  const refrescar = useRefrescarBote(bote.id!)
  const [confirmando, setConfirmando] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [anuncio, setAnuncio] = useState({ texto: '', vez: 0 })
  const bloqueado = paso?.siguiente === 'COMPLETADO' && sinResolver > 0

  const avanzar = () => {
    if (!paso) return
    setError(null)
    cambiar.mutate(
      { id: bote.id!, data: [{ op: 'replace', path: '/estado', value: paso.siguiente }] },
      {
        onSuccess: () => {
          setConfirmando(false)
          setAnuncio((a) => ({ texto: paso.hecho, vez: a.vez + 1 }))
        },
        onError: (e) => {
          setConfirmando(false)
          const tipo = e instanceof ApiError ? tipoError(e.body) : undefined
          setError(
            tipo === 'aportaciones-sin-resolver'
              ? 'Quedan aportaciones sin resolver: confírmalas o recházalas antes de completar el bote.'
              : tipo === 'transicion-estado-no-valida'
                ? 'El bote ya había cambiado de estado. Te enseñamos cómo está ahora.'
                : e instanceof ApiError && e.status === 403
                  ? 'Solo quien organiza el bote puede cambiar su estado.'
                  : mensajeGeneral(e),
          )
        },
        onSettled: () => refrescar(),
      },
    )
  }

  return (
    <section aria-labelledby="titulo-estado" className={paso || error ? '' : 'hidden'}>
      {/* El estado ya se ve arriba, en la etiqueta del bote: aquí solo el paso siguiente (para el lector, también el actual). */}
      <h2 id="titulo-estado" className="sr-only">
        Estado del bote: {AHORA[estado]}
      </h2>
      {paso && (
        <div>
          {bloqueado && (
            <p id="por-que-no" className="mb-3 text-[0.9375rem] text-tinta-suave">
              Para completarlo, antes confirma o rechaza{' '}
              {sinResolver === 1 ? 'la aportación que queda sin resolver' : `las ${sinResolver} aportaciones que quedan sin resolver`}.
            </p>
          )}
          {confirmando ? (
            <Confirmacion
              pregunta={paso.pregunta}
              textoSi="Sí, seguir"
              textoCargando="Cambiando…"
              cargando={cambiar.isPending}
              onSi={avanzar}
              onNo={() => setConfirmando(false)}
            >
              {paso.detalle}
            </Confirmacion>
          ) : (
            <Boton
              variante="secundario"
              tamano="compacto"
              disabled={bloqueado}
              aria-describedby={bloqueado ? 'por-que-no' : undefined}
              onClick={() => setConfirmando(true)}
              className="w-full disabled:cursor-not-allowed disabled:opacity-50"
            >
              {paso.boton}
            </Boton>
          )}
        </div>
      )}
      {error && (
        <div className="mt-3">
          <Aviso tipo="error">{error}</Aviso>
        </div>
      )}
      <Anuncio {...anuncio} />
    </section>
  )
}
