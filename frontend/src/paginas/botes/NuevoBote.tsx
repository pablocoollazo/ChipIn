import { useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { erroresDeCampo, mensajeGeneral } from '../../api/errores'
import { usePostGrupos } from '../../api/generated/endpoints/grupos/grupos'
import { usePutGruposGrupoIdRegalo } from '../../api/generated/endpoints/regalo/regalo'
import { esUrl, tiendaDesdeUrl } from '../bote/regalo/dominio'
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
import { validarPersonas } from '../bote/partes'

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
  const enlazar = usePutGruposGrupoIdRegalo()
  const [general, setGeneral] = useState<string | null>(null)
  const { valores, props, validar, marcar, anuncio } = useFormulario(
    { nombre: '', enlace: '', importe: '', personas: '', fecha: '', descripcion: '' },
    {
      nombre: (v) => requerido('Ponle un nombre al bote.')(v) ?? maximo(v.trim(), 100),
      enlace: (v) =>
        v.trim() === '' ? undefined : !esUrl(v) ? 'Tiene que ser un enlace que empiece por https://' : maximo(v.trim(), 1000),
      // Opcional si hay regalo: entonces la meta es su precio (lo comprueba enviar, porque depende del enlace)
      importe: (v) => (v.trim() === '' ? undefined : validarImporte('')(v)),
      personas: validarPersonas,
      fecha: validarFecha,
      descripcion: (v) => maximo(v.trim(), 1000),
    },
  )
  const objetivo = leerImporte(valores.importe)
  const personas = Number(valores.personas.trim())
  const parte =
    !validarPersonas(valores.personas) && personas > 0 && objetivo > 0 && !validarImporte('')(valores.importe)
      ? Math.ceil((objetivo * 100) / personas) / 100
      : undefined

  const enviar = (e: React.FormEvent) => {
    e.preventDefault()
    if (crear.isPending || enlazar.isPending) return
    setGeneral(null)
    if (!validar()) return
    const enlace = valores.enlace.trim()
    const sinMeta = 'Pon cuánto queréis juntar, o el enlace del regalo.'
    if (!enlace && !valores.importe.trim()) return marcar({ importe: sinMeta }, sinMeta)
    crear.mutate(
      {
        data: {
          nombre: valores.nombre.trim(),
          importeObjetivo: valores.importe.trim() ? objetivo : undefined,
          descripcion: valores.descripcion.trim() || undefined,
          fechaLimite: valores.fecha || undefined,
          personasPrevistas: valores.personas.trim() ? personas : undefined,
        },
      },
      {
        onSuccess: async (bote) => {
          // Con enlace, el regalo se enlaza ya: el backend saca de la tienda el precio (la meta, si no se puso) y el
          // nombre. Si falla, el bote queda creado igual y el regalo se puede enlazar desde su página.
          if (enlace) {
            await enlazar
              .mutateAsync({ grupoId: bote.id!, data: { url: enlace, tienda: tiendaDesdeUrl(enlace) } })
              .catch(() => undefined)
          }
          queryClient.invalidateQueries({ queryKey: [`/usuarios/${usuarioId}/grupos`] })
          navigate(`/botes/${bote.id}`, { replace: true, state: { recienCreado: true } })
        },
        onError: (error) => {
          const c = erroresDeCampo(error)
          const campos = {
            nombre: c.nombre,
            enlace: undefined,
            importe: c.importeObjetivo,
            personas: c.personasPrevistas,
            fecha: c.fechaLimite,
            descripcion: c.descripcion,
          }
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
          Pon una meta, o el regalo que queréis comprar, y pasa el código al grupo. Cada uno paga por Bizum o en mano, y
          tú confirmas lo que llega.
        </p>

        <form onSubmit={enviar} noValidate className="mt-8 flex flex-col gap-5">
          <Campo
            etiqueta="Nombre del bote"
            ayuda="Por ejemplo: Regalo cumple Ana, o Casa rural de marzo."
            autoComplete="off"
            {...props('nombre')}
          />
          <Campo
            etiqueta="Enlace del regalo (opcional)"
            type="url"
            inputMode="url"
            autoComplete="off"
            placeholder="https://www.amazon.es/…"
            ayuda="Si es para comprar algo: la meta será su precio y lo vigilamos."
            {...props('enlace')}
          />
          <div className="grid gap-5 sm:grid-cols-2">
            <Campo
              etiqueta={valores.enlace.trim() ? 'Cuánto queréis juntar (opcional)' : 'Cuánto queréis juntar'}
              inputMode="decimal"
              autoComplete="off"
              sufijo="€"
              ayuda={valores.enlace.trim() ? 'Vacío: el precio del regalo.' : undefined}
              {...props('importe')}
            />
            <Campo
              etiqueta="Cuántos sois (opcional)"
              inputMode="numeric"
              autoComplete="off"
              ayuda={parte !== undefined ? `Tocáis a ${euros(parte)} cada uno.` : 'Para repartir el objetivo.'}
              {...props('personas')}
            />
            <Campo
              className="sm:col-span-2"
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
            <Boton type="submit" cargando={crear.isPending || enlazar.isPending} textoCargando="Creando el bote…" className="sm:flex-1">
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
