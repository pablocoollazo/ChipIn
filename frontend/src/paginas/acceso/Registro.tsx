import { useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router'
import { ApiError } from '../../api/cliente'
import { erroresDeCampo, mensajeGeneral } from '../../api/errores'
import { usePostTokens } from '../../api/generated/endpoints/autenticación/autenticación'
import { usePostUsuarios } from '../../api/generated/endpoints/usuarios/usuarios'
import { codigoInvitacion, leerEstadoAcceso, type EstadoAcceso } from '../../auth/destino'
import { Anuncio } from '../../componentes/Anuncio'
import { Aviso } from '../../componentes/Aviso'
import { Boton } from '../../componentes/Boton'
import { Campo } from '../../componentes/Campo'
import { useTitulo } from '../../componentes/useTitulo'
import { claseEnlace, MarcoAcceso } from './MarcoAcceso'
import { useFormulario } from '../../formularios/useFormulario'
import { validarEmail, validarNombre, validarPassword } from '../../formularios/validacion'

// /registro. Crea la cuenta (POST /usuarios) y entra con las mismas credenciales (POST /tokens):
// el mutator guarda los tokens y SinSesion lleva al destino. Si el login falla después de crear la
// cuenta, se manda a /entrar con el email puesto. Los enlaces de invitación llegan aquí (RequiereSesion).

type Paso = 'libre' | 'creando' | 'entrando'

export const Registro = () => {
  useTitulo('Crear cuenta')
  const { state } = useLocation()
  const navigate = useNavigate()
  const acceso = leerEstadoAcceso(state)
  const invitacion = codigoInvitacion(acceso)
  const registro = usePostUsuarios()
  const login = usePostTokens()
  // Estado propio y no isPending de cada mutación: entre una petición y la siguiente no debe haber un
  // instante con el botón activo.
  const [paso, setPaso] = useState<Paso>('libre')
  const [general, setGeneral] = useState<string | null>(null)
  const [enfocar] = useState(() => window.matchMedia('(pointer: fine)').matches)
  const { valores, props, validar, marcar, anuncio } = useFormulario(
    { nombre: '', email: '', password: '' },
    { nombre: validarNombre, email: validarEmail, password: validarPassword },
  )

  const enviar = async (e: React.FormEvent) => {
    e.preventDefault()
    if (paso !== 'libre') return
    setGeneral(null)
    if (!validar()) return
    const email = valores.email.trim()
    setPaso('creando')

    try {
      await registro.mutateAsync({ data: { nombre: valores.nombre.trim(), email, password: valores.password } })
    } catch (error) {
      setPaso('libre')
      if (error instanceof ApiError && error.status === 409) {
        const aEntrar: EstadoAcceso = { desde: acceso.desde, email }
        return marcar(
          {
            email: (
              <>
                Ya hay una cuenta con este email.{' '}
                <Link to="/entrar" state={aEntrar} className={claseEnlace}>
                  Entrar con él
                </Link>
              </>
            ),
          },
          'Ya hay una cuenta con este email.',
        )
      }
      const campos = erroresDeCampo(error)
      if (Object.keys(campos).length > 0) return marcar(campos, 'Revisa los campos marcados.')
      return setGeneral(mensajeGeneral(error))
    }

    setPaso('entrando')
    try {
      await login.mutateAsync({ data: { email, password: valores.password } })
    } catch {
      const aEntrar: EstadoAcceso = { desde: acceso.desde, email, aviso: 'cuenta-creada' }
      navigate('/entrar', { replace: true, state: aEntrar })
    }
  }

  return (
    <MarcoAcceso invitacion={invitacion}>
      <h1 className="text-[2rem] leading-[1.05] font-bold tracking-[-0.025em] sm:text-[2.75rem]">
        {invitacion ? 'Crea tu cuenta y únete' : 'Crea tu cuenta'}
      </h1>
      <p className="mt-3 text-[1.0625rem] text-tinta-suave">
        {invitacion ? (
          <>
            Al terminar te llevamos a la invitación <span className="cifra font-semibold text-tinta">{invitacion}</span>.
          </>
        ) : (
          'En un minuto estás dentro, y aquí no te pedimos datos del banco.'
        )}
      </p>

      <form onSubmit={enviar} noValidate className="mt-7 flex flex-col gap-4 sm:mt-9 sm:gap-5">
        <Campo
          etiqueta="Tu nombre"
          autoComplete="name"
          ayuda="Es lo que verán tus amigos en el bote."
          autoFocus={enfocar}
          {...props('nombre')}
        />
        <Campo etiqueta="Email" type="email" autoComplete="email" inputMode="email" spellCheck={false} {...props('email')} />
        <Campo etiqueta="Contraseña" type="password" autoComplete="new-password" {...props('password')} />
        {general && <Aviso tipo="error">{general}</Aviso>}
        <Boton
          type="submit"
          cargando={paso !== 'libre'}
          textoCargando={paso === 'creando' ? 'Creando tu cuenta…' : 'Entrando…'}
          className="mt-1 w-full"
        >
          Crear cuenta y entrar
        </Boton>
        <Anuncio {...anuncio} />
      </form>

      <p className="mt-7 text-tinta-suave">
        ¿Ya tienes cuenta?{' '}
        <Link to="/entrar" state={{ desde: acceso.desde }} className={claseEnlace}>
          Entra
        </Link>
      </p>
    </MarcoAcceso>
  )
}
