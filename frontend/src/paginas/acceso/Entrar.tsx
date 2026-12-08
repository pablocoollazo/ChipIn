import { useEffect, useState } from 'react'
import { Link, useLocation } from 'react-router'
import { ApiError } from '../../api/cliente'
import { erroresDeCampo, mensajeGeneral } from '../../api/errores'
import { usePostTokens } from '../../api/generated/endpoints/autenticación/autenticación'
import { codigoInvitacion, leerEstadoAcceso } from '../../auth/destino'
import { Anuncio } from '../../componentes/Anuncio'
import { Aviso } from '../../componentes/Aviso'
import { Boton } from '../../componentes/Boton'
import { Campo } from '../../componentes/Campo'
import { useTitulo } from '../../componentes/useTitulo'
import { claseEnlace, MarcoAcceso } from './MarcoAcceso'
import { useFormulario } from '../../formularios/useFormulario'
import { requerido } from '../../formularios/validacion'

// /entrar. Tras un login correcto el mutator guarda los tokens y SinSesion lleva al destino.
// El login solo exige que los campos no estén vacíos (AutenticacionDTO): el formato del email no se
// comprueba aquí, porque la API respondería igual, con un 401.

/** Foco automático solo con ratón: en el móvil abriría el teclado y taparía la pantalla. */
const conRaton = () => window.matchMedia('(pointer: fine)').matches

const NO_COINCIDEN = 'El email o la contraseña no coinciden. Revisa los dos.'
// La API no tiene recuperación de contraseña: se dice tal cual, sin prometer nada.
const SIN_RECUPERACION = ' Si no la recuerdas, por ahora Chip In no puede recuperarla.'

export const Entrar = () => {
  useTitulo('Entrar')
  const { state } = useLocation()
  const acceso = leerEstadoAcceso(state)
  const invitacion = codigoInvitacion(acceso)
  const login = usePostTokens()
  const [general, setGeneral] = useState<string | null>(null)
  const [rechazos, setRechazos] = useState(0)
  const [enfocar] = useState(() => (conRaton() ? (acceso.email ? 'password' : 'email') : null))
  const { valores, props, validar, marcar, anunciar, anuncio } = useFormulario(
    { email: acceso.email ?? '', password: '' },
    { email: requerido('Escribe tu email.'), password: requerido('Escribe la contraseña.') },
  )
  const cuentaCreada = acceso.aviso === 'cuenta-creada'

  // El aviso ya está en la página al llegar, así que la región aria-live no lo leería por sí sola.
  useEffect(() => {
    if (!cuentaCreada) return
    const t = setTimeout(() => anunciar('Tu cuenta está creada. Entra con tu contraseña para seguir.'), 300)
    return () => clearTimeout(t)
  }, [cuentaCreada, anunciar])

  const enviar = (e: React.FormEvent) => {
    e.preventDefault()
    setGeneral(null)
    if (!validar()) return
    login.mutate(
      { data: { email: valores.email.trim(), password: valores.password } },
      {
        onError: (error) => {
          if (error instanceof ApiError && error.status === 401) {
            const mensaje = NO_COINCIDEN + (rechazos >= 1 ? SIN_RECUPERACION : '')
            setRechazos((n) => n + 1)
            return marcar({ password: mensaje }, mensaje)
          }
          const campos = erroresDeCampo(error)
          if (Object.keys(campos).length > 0) return marcar(campos, 'Revisa los campos marcados.')
          setGeneral(mensajeGeneral(error))
        },
      },
    )
  }

  return (
    <MarcoAcceso invitacion={invitacion}>
      <h1 className="text-[2rem] leading-[1.05] font-bold tracking-[-0.025em] sm:text-[2.75rem]">
        {invitacion ? 'Entra para unirte' : 'Entra a ver cómo va el bote'}
      </h1>
      {invitacion && (
        <p className="mt-3 text-[1.0625rem] text-tinta-suave">
          Cuando entres, te llevamos a la invitación <span className="cifra font-semibold text-tinta">{invitacion}</span>.
        </p>
      )}

      {cuentaCreada && (
        <div className="mt-7">
          <Aviso tipo="info" titulo="Cuenta creada.">
            Entra con tu contraseña para seguir.
          </Aviso>
        </div>
      )}

      <form onSubmit={enviar} noValidate className="mt-7 flex flex-col gap-4 sm:mt-9 sm:gap-5">
        <Campo
          etiqueta="Email"
          type="email"
          autoComplete="username"
          inputMode="email"
          spellCheck={false}
          autoFocus={enfocar === 'email'}
          {...props('email')}
        />
        <Campo etiqueta="Contraseña" type="password" autoComplete="current-password" autoFocus={enfocar === 'password'} {...props('password')} />
        {general && <Aviso tipo="error">{general}</Aviso>}
        <Boton type="submit" cargando={login.isPending} textoCargando="Entrando…" className="mt-1 w-full">
          Entrar
        </Boton>
        <Anuncio {...anuncio} />
      </form>

      <p className="mt-7 text-tinta-suave">
        ¿Primera vez?{' '}
        <Link to="/registro" state={{ desde: acceso.desde }} className={claseEnlace}>
          Crea tu cuenta
        </Link>
      </p>
    </MarcoAcceso>
  )
}
