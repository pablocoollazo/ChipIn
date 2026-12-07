import { useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { ApiError } from '../../api/cliente'
import { erroresDeCampo, mensajeGeneral } from '../../api/errores'
import { getUsuariosIdGrupos, usePostMiembros } from '../../api/generated/endpoints/grupos/grupos'
import type { GrupoDTO } from '../../api/generated/model'
import { FORMATO_CODIGO, normalizarCodigo } from '../../auth/destino'
import { useUsuarioId } from '../../auth/sesion'
import { useNombreUsuario } from '../../auth/useNombreUsuario'
import { Anuncio } from '../../componentes/Anuncio'
import { Aviso } from '../../componentes/Aviso'
import { Boton } from '../../componentes/Boton'
import { claseBoton } from '../../componentes/claseBoton'
import { Campo } from '../../componentes/Campo'
import { Tarro } from '../../componentes/Tarro'
import { useTitulo } from '../../componentes/useTitulo'
import { useFormulario } from '../../formularios/useFormulario'
import { claseEnlace } from '../acceso/MarcoAcceso'

// /unirse: el único sitio desde el que se entra en un bote con su código (POST /miembros).
// Sin ?codigo= enseña el campo vacío; con ?codigo= (el enlace que se comparte) viene relleno, y se une
// al pulsar: nadie entra en un bote sin decidirlo.

const validarCodigo = (crudo: string) => {
  const codigo = normalizarCodigo(crudo)
  if (!codigo) return 'Escribe el código del bote.'
  if (codigo.length > 12) return `Los códigos tienen como mucho 12 caracteres (este tiene ${codigo.length}).`
  if (!/^[A-Z0-9]+$/.test(codigo)) return 'El código solo lleva letras y números.'
  if (!FORMATO_CODIGO.test(codigo)) return 'Al código le faltan caracteres: tiene al menos 4.'
  return undefined
}

export const Unirse = () => {
  useTitulo('Unirme a un bote')
  const [params] = useSearchParams()
  const usuarioId = useUsuarioId()!
  const nombre = useNombreUsuario()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const unirse = usePostMiembros()
  const [buscando, setBuscando] = useState(false)
  const [yaDentro, setYaDentro] = useState<GrupoDTO | null>(null)
  const [general, setGeneral] = useState<string | null>(null)
  const delEnlace = normalizarCodigo(params.get('codigo') ?? '').slice(0, 40)
  const { valores, props, validar, marcar, anunciar, anuncio } = useFormulario({ codigo: delEnlace }, { codigo: validarCodigo })

  /** Tras un 409: si el bote es mío, "Ir al bote"; si no, es que está cerrado. */
  const buscarEntreMisBotes = async (codigo: string) => {
    try {
      const { content } = await getUsuariosIdGrupos(usuarioId, { size: 100 })
      return content.find((g) => g.codigoInvitacion === codigo) ?? null
    } catch {
      return null
    }
  }

  const enviar = (e: React.FormEvent) => {
    e.preventDefault()
    if (unirse.isPending || buscando) return
    setGeneral(null)
    setYaDentro(null)
    if (!validar()) return
    const codigo = normalizarCodigo(valores.codigo)

    unirse.mutate(
      { data: { codigoInvitacion: codigo } },
      {
        onSuccess: (miembro) => {
          queryClient.invalidateQueries({ queryKey: [`/usuarios/${usuarioId}/grupos`] })
          navigate(miembro.grupoId ? `/botes/${miembro.grupoId}` : '/botes', { replace: true })
        },
        onError: async (error) => {
          if (error instanceof ApiError && error.status === 404) {
            return marcar(
              { codigo: 'No hay ningún bote con este código. Revísalo o pídeselo otra vez a quien organiza.' },
              'No hay ningún bote con este código.',
            )
          }
          if (error instanceof ApiError && error.status === 409) {
            setBuscando(true)
            const mio = await buscarEntreMisBotes(codigo)
            setBuscando(false)
            if (mio) {
              setYaDentro(mio)
              return anunciar(`Ya estás en el bote ${mio.nombre}.`)
            }
            return marcar(
              { codigo: 'Este bote ya está cerrado: quien lo organiza no admite a nadie más.' },
              'Este bote ya está cerrado.',
            )
          }
          const campos = erroresDeCampo(error)
          if (campos.codigoInvitacion) return marcar({ codigo: campos.codigoInvitacion }, campos.codigoInvitacion)
          setGeneral(mensajeGeneral(error))
        },
      },
    )
  }

  return (
    <div className="mx-auto max-w-[30rem] lg:mx-0 lg:pt-6">
      {/* Tu moneda, sobre la tapa, esperando a entrar. */}
      <Tarro
        className="h-28 w-auto"
        fondo="papel"
        radio={30}
        confirmadas={[]}
        pendientes={nombre ? [nombre.charAt(0).toUpperCase()] : []}
      />
      <h1 className="mt-5 font-titulo text-[2rem] leading-tight font-bold tracking-[-0.02em] sm:text-[2.5rem]">
        Unirme a un bote
      </h1>
      <p className="mt-2 text-[1.0625rem] text-tinta-suave">
        {delEnlace
          ? 'Te han pasado este código. Únete y verás cuánto lleva el bote y quién ha puesto ya.'
          : 'Escribe el código que te ha pasado quien organiza el bote.'}
      </p>

      <form onSubmit={enviar} noValidate className="mt-7 flex flex-col gap-4">
        <Campo
          etiqueta="Código del bote"
          autoComplete="off"
          autoCapitalize="characters"
          spellCheck={false}
          enterKeyHint="go"
          style={{ textTransform: 'uppercase', letterSpacing: '0.06em' }}
          className="[&_input]:font-titulo [&_input]:font-semibold"
          {...props('codigo')}
        />
        {yaDentro && (
          <Aviso tipo="info" titulo="Ya estás en este bote.">
            <span className="[overflow-wrap:anywhere]">{yaDentro.nombre}</span>
            <Link to={`/botes/${yaDentro.id}`} className={`${claseBoton('secundario', 'compacto')} mt-3 flex w-full`}>
              Ir al bote
            </Link>
          </Aviso>
        )}
        {general && <Aviso tipo="error">{general}</Aviso>}
        <Boton type="submit" cargando={unirse.isPending || buscando} textoCargando="Uniéndote…" className="w-full">
          Unirme al bote
        </Boton>
        <Anuncio {...anuncio} />
      </form>

      <p className="mt-7 text-tinta-suave">
        <Link to="/botes" className={claseEnlace}>
          Volver a mis botes
        </Link>
      </p>
    </div>
  )
}
