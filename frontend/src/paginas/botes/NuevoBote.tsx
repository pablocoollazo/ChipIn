import { useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { erroresDeCampo, mensajeGeneral } from '../../api/errores'
import { usePostGrupos } from '../../api/generated/endpoints/grupos/grupos'
import { useUsuarioId } from '../../auth/sesion'
import { Anuncio } from '../../componentes/Anuncio'
import { AreaTexto } from '../../componentes/AreaTexto'
import { Aviso } from '../../componentes/Aviso'
import { Boton } from '../../componentes/Boton'
import { Campo } from '../../componentes/Campo'
import { claseBoton } from '../../componentes/claseBoton'
import { Tarro } from '../../componentes/Tarro'
import { useTitulo } from '../../componentes/useTitulo'
import { euros, hoy } from '../../formato'
import { useFormulario } from '../../formularios/useFormulario'
import { leerImporte, maximo, requerido, validarImporte } from '../../formularios/validacion'

// /botes/nuevo: crear un bote (POST /grupos) con las reglas de GrupoDTO. Al crearlo, al detalle, que enseña
// el código para pasarlo al grupo. En escritorio, a la derecha, el tarro se va etiquetando mientras se escribe.

/** "2026-12-07" de hoy, en hora local, para el min del campo de fecha. */
const hoyIso = () => {
  const d = hoy()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

const validarFecha = (v: string) => (v && v < hoyIso() ? 'La fecha límite no puede ser anterior a hoy.' : undefined)

/** La etiqueta del tarro de muestra: el nombre, recortado para que se lea. */
const etiquetaMuestra = (nombre: string) => {
  const n = nombre.trim()
  if (!n) return 'Tu bote'
  return n.length > 16 ? `${n.slice(0, 15).trimEnd()}…` : n
}

export const NuevoBote = () => {
  useTitulo('Crear bote')
  const usuarioId = useUsuarioId()!
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const crear = usePostGrupos()
  const [general, setGeneral] = useState<string | null>(null)
  const { valores, props, validar, marcar, anuncio } = useFormulario(
    { nombre: '', importe: '', fecha: '', descripcion: '' },
    {
      nombre: (v) => requerido('Ponle un nombre al bote.')(v) ?? maximo(v.trim(), 100),
      importe: validarImporte('Escribe cuánto queréis juntar.'),
      fecha: validarFecha,
      descripcion: (v) => maximo(v.trim(), 1000),
    },
  )
  const objetivo = leerImporte(valores.importe)

  const enviar = (e: React.FormEvent) => {
    e.preventDefault()
    if (crear.isPending) return
    setGeneral(null)
    if (!validar()) return
    crear.mutate(
      {
        data: {
          nombre: valores.nombre.trim(),
          importeObjetivo: objetivo,
          descripcion: valores.descripcion.trim() || undefined,
          fechaLimite: valores.fecha || undefined,
        },
      },
      {
        onSuccess: (bote) => {
          queryClient.invalidateQueries({ queryKey: [`/usuarios/${usuarioId}/grupos`] })
          navigate(`/botes/${bote.id}`, { replace: true, state: { recienCreado: true } })
        },
        onError: (error) => {
          const c = erroresDeCampo(error)
          const campos = { nombre: c.nombre, importe: c.importeObjetivo, fecha: c.fechaLimite, descripcion: c.descripcion }
          if (Object.values(campos).some(Boolean)) return marcar(campos, 'Revisa los campos marcados.')
          setGeneral(mensajeGeneral(error))
        },
      },
    )
  }

  return (
    <div className="mx-auto grid max-w-[64rem] gap-12 lg:mx-0 lg:grid-cols-[minmax(0,34rem)_1fr] lg:pt-2">
      <div>
        <h1 className="font-titulo text-[2rem] leading-tight font-bold tracking-[-0.02em] sm:text-[2.5rem]">Crear bote</h1>
        <p className="mt-2 text-[1.0625rem] text-tinta-suave">
          Pon una meta y pasa el código al grupo. El dinero no pasa por Chip In: cada uno paga por Bizum o en mano, y
          tú confirmas lo que llega.
        </p>

        <form onSubmit={enviar} noValidate className="mt-8 flex flex-col gap-5">
          <Campo
            etiqueta="Nombre del bote"
            ayuda="Por ejemplo: Regalo cumple Ana, o Casa rural de marzo."
            autoComplete="off"
            {...props('nombre')}
          />
          <div className="grid gap-5 sm:grid-cols-2">
            <Campo etiqueta="Cuánto queréis juntar" inputMode="decimal" autoComplete="off" sufijo="€" {...props('importe')} />
            <Campo
              etiqueta="Fecha límite (opcional)"
              type="date"
              min={hoyIso()}
              {...props('fecha')}
            />
          </div>
          <AreaTexto
            etiqueta="Descripción (opcional)"
            ayuda="Lo que el grupo debe saber: qué se compra, a quién se hace el Bizum…"
            {...props('descripcion')}
          />
          {general && <Aviso tipo="error">{general}</Aviso>}
          <div className="mt-1 flex flex-col-reverse gap-3 sm:flex-row">
            <Link to="/botes" className={`${claseBoton('secundario')} sm:w-auto`}>
              Cancelar
            </Link>
            <Boton type="submit" cargando={crear.isPending} textoCargando="Creando el bote…" className="sm:flex-1">
              Crear bote
            </Boton>
          </div>
          <Anuncio {...anuncio} />
        </form>
      </div>

      {/* Solo decorativo: el tarro que se va a crear, con su nombre en la etiqueta. */}
      <div aria-hidden="true" className="hidden lg:flex lg:flex-col lg:items-center lg:pt-24">
        <Tarro className="h-80 w-auto" fondo="papel" confirmadas={[]} pendientes={[]} etiqueta={{ titulo: etiquetaMuestra(valores.nombre) }} />
        <p className="cifra mt-5 text-[1.5rem] font-bold">
          0 € <span className="font-semibold text-tinta-suave">de {Number.isNaN(objetivo) || objetivo <= 0 ? '…' : euros(objetivo)}</span>
        </p>
      </div>
    </div>
  )
}
