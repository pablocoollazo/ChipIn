import { useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link } from 'react-router'
import { ApiError } from '../../api/cliente'
import { erroresDeCampo, mensajeGeneral } from '../../api/errores'
import {
  getGetUsuariosIdQueryKey,
  useDeleteUsuariosId,
  useGetUsuariosId,
  usePatchUsuariosId,
  usePutUsuariosId,
} from '../../api/generated/endpoints/usuarios/usuarios'
import type { OperacionPatch, UsuarioDTO } from '../../api/generated/model'
import { sesion, useUsuarioId } from '../../auth/sesion'
import { Anuncio } from '../../componentes/Anuncio'
import { Aviso } from '../../componentes/Aviso'
import { Boton } from '../../componentes/Boton'
import { Campo } from '../../componentes/Campo'
import { Confirmacion } from '../../componentes/Confirmacion'
import { useTitulo } from '../../componentes/useTitulo'
import { fechaCorta } from '../../formato'
import { useFormulario } from '../../formularios/useFormulario'
import { validarEmail, validarNombre, validarPassword } from '../../formularios/validacion'
import { tipoError } from '../bote/useBote'
import { claseEnlace } from '../acceso/MarcoAcceso'

// /cuenta: tus datos (PATCH /usuarios/{id}, solo lo que cambia), la contraseña (PUT /usuarios/{id}, que sustituye
// el usuario entero: nombre y email actuales más la contraseña nueva) y borrar la cuenta (DELETE /usuarios/{id}).
// El backend no deja borrarla si organizas algún bote o tienes aportaciones; se explica en vez de esconder el botón.

const claseSeccion = 'rounded-2xl border border-linea bg-superficie p-5 sm:p-6'
const claseTituloSeccion = 'font-titulo text-[1.375rem] leading-tight font-bold'

const Datos = ({ usuario }: { usuario: UsuarioDTO }) => {
  const queryClient = useQueryClient()
  const guardar = usePatchUsuariosId()
  const [general, setGeneral] = useState<string | null>(null)
  const { valores, props, validar, marcar, anunciar, anuncio } = useFormulario(
    { nombre: usuario.nombre, email: usuario.email },
    { nombre: validarNombre, email: validarEmail },
  )
  const nombre = valores.nombre.trim()
  const email = valores.email.trim()
  const cambios: OperacionPatch[] = [
    ...(nombre !== usuario.nombre ? [{ op: 'replace' as const, path: '/nombre', value: nombre }] : []),
    ...(email !== usuario.email ? [{ op: 'replace' as const, path: '/email', value: email }] : []),
  ]

  const enviar = (e: React.FormEvent) => {
    e.preventDefault()
    if (guardar.isPending || cambios.length === 0) return
    setGeneral(null)
    if (!validar()) return
    guardar.mutate(
      { id: usuario.id!, data: cambios },
      {
        onSuccess: (nuevo) => {
          queryClient.setQueryData(getGetUsuariosIdQueryKey(usuario.id!), nuevo)
          // El nombre sale en los miembros y aportaciones de cada bote.
          queryClient.invalidateQueries({ predicate: ({ queryKey }) => String(queryKey[0]).startsWith('/grupos/') })
          anunciar('Datos guardados.')
        },
        onError: (error) => {
          if (error instanceof ApiError && error.status === 409) {
            return marcar({ email: 'Ya hay otra cuenta con este email.' }, 'Ya hay otra cuenta con este email.')
          }
          const c = erroresDeCampo(error)
          if (c.nombre || c.email) return marcar({ nombre: c.nombre, email: c.email }, 'Revisa los campos marcados.')
          setGeneral(mensajeGeneral(error))
        },
      },
    )
  }

  return (
    <section aria-labelledby="titulo-datos" className={claseSeccion}>
      <h2 id="titulo-datos" className={claseTituloSeccion}>
        Tus datos
      </h2>
      <form onSubmit={enviar} noValidate className="mt-4 flex flex-col gap-5">
        <Campo etiqueta="Nombre" ayuda="Es lo que ven tus amigos en los botes." autoComplete="name" {...props('nombre')} />
        <Campo etiqueta="Email" type="email" autoComplete="email" inputMode="email" spellCheck={false} {...props('email')} />
        {general && <Aviso tipo="error">{general}</Aviso>}
        {guardar.isSuccess && cambios.length === 0 && <p className="text-[0.9375rem] text-tinta-suave">Guardado.</p>}
        <Boton type="submit" tamano="compacto" disabled={cambios.length === 0} cargando={guardar.isPending} textoCargando="Guardando…" className="self-start disabled:cursor-default disabled:opacity-50">
          Guardar cambios
        </Boton>
        <Anuncio {...anuncio} />
      </form>
    </section>
  )
}

const noCoincide = 'No coincide con la contraseña nueva.'

const Contrasena = ({ usuario }: { usuario: UsuarioDTO }) => {
  const cambiar = usePutUsuariosId()
  const [general, setGeneral] = useState<string | null>(null)
  const [hecho, setHecho] = useState(false)
  const { valores, props, validar, marcar, anunciar, anuncio, reiniciar } = useFormulario(
    { nueva: '', repetida: '' },
    { nueva: validarPassword, repetida: (v) => (v === '' ? 'Repite la contraseña nueva.' : undefined) },
  )

  const enviar = (e: React.FormEvent) => {
    e.preventDefault()
    if (cambiar.isPending) return
    setGeneral(null)
    setHecho(false)
    if (!validar()) return
    if (valores.repetida !== valores.nueva) return marcar({ repetida: noCoincide }, noCoincide)
    cambiar.mutate(
      { id: usuario.id!, data: { nombre: usuario.nombre, email: usuario.email, password: valores.nueva } },
      {
        onSuccess: () => {
          reiniciar()
          setHecho(true)
          anunciar('Contraseña cambiada.')
        },
        onError: (error) => {
          const c = erroresDeCampo(error)
          if (c.password) return marcar({ nueva: c.password }, c.password)
          setGeneral(mensajeGeneral(error))
        },
      },
    )
  }

  return (
    <section aria-labelledby="titulo-contrasena" className={claseSeccion}>
      <h2 id="titulo-contrasena" className={claseTituloSeccion}>
        Contraseña
      </h2>
      <form onSubmit={enviar} noValidate className="mt-4 flex flex-col gap-5">
        <Campo etiqueta="Contraseña nueva" type="password" autoComplete="new-password" {...props('nueva')} />
        <Campo etiqueta="Repítela" type="password" autoComplete="new-password" {...props('repetida')} />
        {general && <Aviso tipo="error">{general}</Aviso>}
        {hecho && <Aviso tipo="info" titulo="Contraseña cambiada.">La próxima vez entra con la nueva.</Aviso>}
        <Boton type="submit" tamano="compacto" cargando={cambiar.isPending} textoCargando="Cambiando…" className="self-start">
          Cambiar contraseña
        </Boton>
        <Anuncio {...anuncio} />
      </form>
    </section>
  )
}

const BorrarCuenta = ({ usuario }: { usuario: UsuarioDTO }) => {
  const queryClient = useQueryClient()
  const borrar = useDeleteUsuariosId()
  const [confirmando, setConfirmando] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const confirmar = () => {
    setError(null)
    borrar.mutate(
      { id: usuario.id! },
      {
        onSuccess: () => {
          sesion.cerrar()
          queryClient.clear()
        },
        onError: (e) => {
          setConfirmando(false)
          const tipo = e instanceof ApiError ? tipoError(e.body) : undefined
          setError(
            tipo === 'usuario-con-grupos'
              ? 'No puedes borrar la cuenta mientras organices algún bote.'
              : tipo === 'usuario-con-aportaciones'
                ? 'No puedes borrar la cuenta porque tienes aportaciones apuntadas en algún bote: el resto del grupo las necesita para cuadrar las cuentas.'
                : mensajeGeneral(e),
          )
        },
      },
    )
  }

  return (
    <section aria-labelledby="titulo-borrar" className={claseSeccion}>
      <h2 id="titulo-borrar" className={claseTituloSeccion}>
        Borrar la cuenta
      </h2>
      <p className="mt-2 text-tinta-suave">
        Saldrás de los botes en los que estás. Solo se puede si no organizas ningún bote y no tienes aportaciones.
      </p>
      <div className="mt-4">
        {confirmando ? (
          <Confirmacion
            pregunta="¿Borrar tu cuenta?"
            textoSi="Sí, borrarla"
            textoCargando="Borrando…"
            cargando={borrar.isPending}
            onSi={confirmar}
            onNo={() => setConfirmando(false)}
          >
            No se puede deshacer.
          </Confirmacion>
        ) : (
          <Boton variante="secundario" tamano="compacto" onClick={() => setConfirmando(true)}>
            Borrar mi cuenta
          </Boton>
        )}
      </div>
      {error && (
        <div className="mt-3">
          <Aviso tipo="error">{error}</Aviso>
        </div>
      )}
    </section>
  )
}

export const Cuenta = () => {
  useTitulo('Mi cuenta')
  const usuarioId = useUsuarioId()!
  const usuario = useGetUsuariosId(usuarioId)
  const datos = usuario.data

  return (
    <div className="mx-auto max-w-[40rem] lg:mx-0 2xl:max-w-[84rem]">
      <Link to="/botes" className={`${claseEnlace} text-[0.9375rem]`}>
        Mis botes
      </Link>
      <h1 className="mt-4 font-titulo text-[2rem] leading-tight font-bold tracking-[-0.02em] sm:text-[2.5rem]">Mi cuenta</h1>
      {datos?.fechaRegistro && (
        <p className="mt-2 text-tinta-suave">En Chip In desde el {fechaCorta(new Date(datos.fechaRegistro))}.</p>
      )}

      {usuario.isError && (
        <div className="mt-6 space-y-3">
          <Aviso tipo="error">No hemos podido cargar tu cuenta. {mensajeGeneral(usuario.error)}</Aviso>
          <Boton variante="secundario" tamano="compacto" onClick={() => usuario.refetch()}>
            Reintentar
          </Boton>
        </div>
      )}
      {!datos && !usuario.isError && <p className="mt-6 text-tinta-suave">Cargando…</p>}
      {datos && (
        <div className="mt-8 grid items-start gap-6 2xl:grid-cols-2">
          <Datos usuario={datos} />
          <Contrasena usuario={datos} />
          <div className="2xl:col-span-2 2xl:max-w-[calc(50%-0.75rem)]">
            <BorrarCuenta usuario={datos} />
          </div>
        </div>
      )}
    </div>
  )
}
