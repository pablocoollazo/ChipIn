import { useState } from 'react'
import { erroresDeCampo, mensajeGeneral } from '../../../api/errores'
import { usePutGruposGrupoIdRegalo } from '../../../api/generated/endpoints/regalo/regalo'
import type { RegaloDTO } from '../../../api/generated/model'
import { Aviso } from '../../../componentes/Aviso'
import { Boton } from '../../../componentes/Boton'
import { Campo } from '../../../componentes/Campo'
import { euros } from '../../../formato'
import { useFormulario } from '../../../formularios/useFormulario'
import { leerImporte, maximo, validarImporte } from '../../../formularios/validacion'
import { useRefrescarBote } from '../useBote'
import { nombreDesdeUrl, tiendaDesdeUrl } from './dominio'

// Enlazar o cambiar el regalo (PUT /grupos/{id}/regalo, solo quien organiza). PUT sustituye el regalo entero:
// al cambiarlo se reenvían la imagen y la moneda que ya tenía. Sin nombre escrito, se saca del enlace (el título que
// Amazon pone en la URL), para no enseñar la tienda como si fuera el regalo.

const esUrl = (v: string) => {
  try {
    return ['http:', 'https:'].includes(new URL(v.trim()).protocol)
  } catch {
    return false
  }
}

export const FormRegalo = ({ grupoId, actual, alTerminar }: { grupoId: number; actual?: RegaloDTO; alTerminar: () => void }) => {
  const guardar = usePutGruposGrupoIdRegalo()
  const refrescar = useRefrescarBote(grupoId)
  const [general, setGeneral] = useState<string | null>(null)
  const precioOpcional = validarImporte('')
  const { valores, props, validar, marcar } = useFormulario(
    {
      url: actual?.url ?? '',
      nombre: actual?.nombre ?? '',
      precio: actual?.precioActual !== undefined ? euros(actual.precioActual).replace(/\s?€/, '') : '',
    },
    {
      url: (v) =>
        v.trim() === '' ? 'Pega el enlace del regalo.' : !esUrl(v) ? 'Tiene que ser un enlace que empiece por https://' : maximo(v.trim(), 1000),
      nombre: (v) => maximo(v.trim(), 255),
      precio: (v) => (v.trim() === '' ? undefined : precioOpcional(v)),
    },
  )

  const enviar = (e: React.FormEvent) => {
    e.preventDefault()
    if (guardar.isPending) return
    setGeneral(null)
    if (!validar()) return
    const url = valores.url.trim()
    const mismaUrl = actual?.url === url
    guardar.mutate(
      {
        grupoId,
        data: {
          url,
          nombre: valores.nombre.trim() || nombreDesdeUrl(url),
          precioActual: valores.precio.trim() ? leerImporte(valores.precio) : undefined,
          tienda: (mismaUrl && actual?.tienda) || tiendaDesdeUrl(url),
          imagenUrl: mismaUrl ? actual?.imagenUrl : undefined,
          moneda: actual?.moneda,
        },
      },
      {
        onSuccess: () => {
          refrescar()
          alTerminar()
        },
        onError: (error) => {
          const c = erroresDeCampo(error)
          const campos = { url: c.url, nombre: c.nombre, precio: c.precioActual }
          if (Object.values(campos).some(Boolean)) return marcar(campos, 'Revisa los campos marcados.')
          setGeneral(mensajeGeneral(error))
        },
      },
    )
  }

  return (
    <form onSubmit={enviar} noValidate className="flex flex-col gap-4">
      <Campo etiqueta="Enlace del producto" type="url" inputMode="url" autoComplete="off" placeholder="https://www.amazon.es/…" {...props('url')} />
      <Campo
        etiqueta="Nombre (opcional)"
        autoComplete="off"
        placeholder={nombreDesdeUrl(valores.url.trim())}
        ayuda="Si lo dejas vacío, lo sacamos del enlace."
        {...props('nombre')}
      />
      <Campo etiqueta="Precio ahora (opcional)" inputMode="decimal" autoComplete="off" sufijo="€" {...props('precio')} />
      {general && <Aviso tipo="error">{general}</Aviso>}
      <div className="flex flex-wrap gap-2">
        <Boton type="submit" tamano="compacto" cargando={guardar.isPending} textoCargando="Guardando…">
          {actual ? 'Guardar cambios' : 'Enlazar regalo'}
        </Boton>
        <Boton type="button" variante="secundario" tamano="compacto" onClick={alTerminar}>
          Cancelar
        </Boton>
      </div>
    </form>
  )
}
