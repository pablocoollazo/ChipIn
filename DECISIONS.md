# Decisiones de proyecto — Chip In

Documento vivo con las decisiones definitivas de diseño y arquitectura, para que quede constancia de por qué está hecho así.

## Contexto

Proyecto de una asignatura de 4,5 créditos, hecho en pareja. No es un TFG: alcance ajustado, sin necesidad de justificar novedad académica.

## Arquitectura

- **Gradle** (no Maven), **Java 25 (LTS)**, Spring Boot 4. Inicialmente era Java 26, pero no es LTS, ya no tiene soporte y desaparece de los repos al salir la siguiente versión. La 25 es LTS y es la que usa el proyecto de ejemplo de la asignatura.
- **Package-by-feature**, no por capas: `usuario/`, `grupo/`, `regalo/`, `aportacion/`, cada uno con su entidad, repositorio, servicio y controller juntos. Elegido por ser 2 personas trabajando en paralelo — minimiza conflictos de merge y mantiene cohesionado el código de cada funcionalidad.
- Postgres vía Docker Compose en local.
- DTOs desde el principio en las respuestas del controller (evita `StackOverflowError` por relaciones bidireccionales al serializar con Jackson).
- Paquetes transversales, fuera de las features:
  - `auth/`: todo lo de "quién hace la petición": login (`AutenticacionController`, `AutenticacionService`, `AutenticacionDTO`), JWT (`JwtService`, `JwtAuthenticationFilter`, `JwtAuthenticationEntryPoint`), `@UsuarioActual` + `UsuarioActualResolver`, `NoAutenticadoException` y `SinPermisoException`. Separado para que el cambio de cabecera provisional a JWT solo tocara este paquete (y así fue: ningún controller cambió).
  - `config/`: solo configuración de Spring (`SeguridadConfig`, `WebConfig`, `ErrorController`, `OpenApiConfig`, `SchedulingConfig`).
  - `patch/`: utilidad de JSON Patch compartida por todos los `PATCH` (ver [JSON Patch](#json-patch)). Su `PatchInvalidoException` la convierte en `400` el `ErrorController`.
- Errores: cada feature tiene su propio `@RestControllerAdvice` en su paquete (`UsuarioErrorHandler`, `GrupoErrorHandler`…), para no editar los dos el mismo fichero. `ErrorController` se queda con el `401`/`403` y con los errores propios de Spring (validación, JSON mal formado, `405`, `415`…), y es el único que hereda de `ResponseEntityExceptionHandler`; si lo heredaran varios, competirían por los mismos errores.
- **Dependencias entre servicios**: un servicio inyecta **otro servicio** cuando necesita una regla de negocio que ya está escrita allí (permisos, validaciones, cálculos), para no duplicarla; e inyecta un **repositorio** cuando solo necesita datos (leer, comprobar, guardar o borrar filas).
  - Las dependencias entre servicios van en una sola dirección, de hijo a padre, como en la URL (`AlertaPrecioService` → `RegaloService`). El padre solo usa repositorios del hijo, normalmente para borrar en cascada (`RegaloService` → `AlertaPrecioRepository`). Así no hay dependencias circulares, que impedirían arrancar a Spring.
  - Señal de que toca inyectar el servicio: estar copiando un `if` que ya existe en otro.
- **Transacciones**: los métodos que escriben usan `@Transactional(rollbackFor = Exception.class)`. Por defecto Spring solo deshace con excepciones no comprobadas, y las del proyecto son comprobadas (`extends Exception`).
- Contraseñas hasheadas con BCrypt desde el principio (`usuario.password_hash` no nulo), antes incluso de tener Spring Security, para no tener que migrar datos ni cambiar el esquema al añadirlo.
- **Documentación de la API con Swagger/OpenAPI** (springdoc 3.x, la rama compatible con Spring Boot 4), en la fase 3. Swagger UI en `localhost:8080/swagger-ui.html` y la especificación en `/v3/api-docs`; esas rutas (y `/swagger-ui/**`) son públicas en `SeguridadConfig`.
  - La configuración común está en `config/OpenApiConfig`: datos generales de la API (`@OpenAPIDefinition`) y el esquema de seguridad `jwt` (HTTP bearer). Para probar un endpoint protegido: login en `POST /tokens`, copiar el token de la cabecera `Authorization` **sin** el prefijo `Bearer ` y pegarlo en "Authorize".
  - **Seguridad global**: todos los endpoints exigen `jwt` por defecto. Los públicos lo anulan con `@SecurityRequirements` vacío en el método (`POST /usuarios`, `POST /tokens`, `POST /refresh-tokens` y `DELETE /refresh-tokens`). Al revés (marcar uno a uno los protegidos) un olvido haría que la documentación mintiera; así, un olvido solo deja un candado de más.
  - **`@UsuarioActual` oculto**: springdoc no conoce el `UsuarioActualResolver` y lo mostraría como query param obligatorio. `OpenApiConfig` lo ignora en un bloque `static` (`SpringDocUtils.getConfig().addAnnotationsToIgnore(...)`), así que no hay que ocultarlo endpoint a endpoint.
  - Cada uno anota sus propios controllers. Las anotaciones se pueden generar con IA, pero se revisan: deben quedar documentados los DTOs y todos los códigos de respuesta (`403`, `409`…), porque el frontend se construye a partir de esta especificación.
- **Frontend con ayuda de IA**: el foco de la asignatura es el backend REST, así que el frontend React se desarrolla apoyándose en herramientas de IA para no quitar tiempo al backend. Se declara aquí por transparencia.
  - Herramienta: Claude Code, trabajando sobre la especificación OpenAPI y no sobre suposiciones. La salida de `GET /v3/api-docs` se guarda en `docs/openapi.json` y se regenera cuando cambia la API.
  - El cliente HTTP y los tipos se generan con `orval` desde `openapi.json` (hooks de TanStack Query, `npm run api`), no se escriben a mano: si una llamada no coincide con la API, falla al compilar.
  - **Lo generado se commitea** (`frontend/src/api/generated/`), junto con el `openapi.json` del que sale, para que el repo compile sin ejecutar orval y el cambio de la API se vea en el diff.
  - **Mutator propio** (`frontend/src/api/cliente.ts`), único sitio con `fetch`. Añade `Authorization: Bearer`, guarda los tokens que llegan en las cabeceras del `204` de login y refresh, y ante un `401` renueva una sola vez con `POST /refresh-tokens` y repite la petición; si no puede, cierra la sesión. Las renovaciones simultáneas se agrupan en una, porque rotar dos veces el mismo refresh token se tomaría por un robo. Qué operación usa qué variante sale de la especificación: las de `security: []` van sin token, y las que piden `Idempotency-Key` la generan si el llamante no la da.
  - **Cabeceras de respuesta de springdoc**: salen con `style` y sin `schema`, y orval rechaza la especificación. Se corrige al generar (transformer en `orval.config.ts`) en vez de desactivar la validación; el arreglo definitivo es declarar `schema = @Schema(type = "string")` en los `@Header` del backend.
  - React + Vite en `frontend/`, en el mismo repo. En desarrollo se usa el proxy de Vite hacia `localhost:8080`, así que CORS solo hace falta para desplegar.

## Autenticación (Spring Security + JWT)

Añadida en la rama `feature/auth`, cuando la asignatura llegó a seguridad. Hasta entonces el usuario se identificaba con una cabecera provisional `X-Usuario-Id`.

- **API sin estado**: sesión `STATELESS` y CSRF desactivado (no hay cookies de sesión que proteger). Cada petición se autentica con `Authorization: Bearer <token>`.
- **Rutas públicas**: `POST /usuarios` (registro), `POST /tokens` (login) y `/error`. Todo lo demás exige token.
- **Token**: JWT firmado con **RS256** (par de claves RSA de 2048 bits generado en memoria al arrancar). El `subject` es el id del usuario y dura 15 minutos (`chipin.jwt.access-ttl`). Se usa clave asimétrica para que, si otro servicio tuviera que verificar tokens, le bastara la clave pública.
  - Al principio el par estaba en un keystore `jwt.p12` versionado con su contraseña en `application.properties`. Como el repo es público, esa clave quedó expuesta en el historial (aviso de GitGuardian), así que se descartó y ya no se usa. Generar el par al arrancar evita guardar secretos en el repo y no exige configuración a nadie.
  - Limitación: al reiniciar la app los tokens emitidos dejan de ser válidos. En producción el par se cargaría de fuera del repo (variables de entorno o un gestor de secretos).
- **Login: `POST /tokens`**, con email y contraseña en el body. Responde **`204 No Content`** con el token en la cabecera `Authorization`, igual que el proyecto de ejemplo de la asignatura.
  - Ruta `/tokens` y no `/auth/login` (la del ejemplo) para respetar la regla de URLs sin verbos: el `POST` crea un token.
  - `204` y no `201`: el token no es un recurso que se pueda consultar después con `GET`, así que no hay `Location` coherente que devolver.
  - Las clases se llaman `Autenticacion*` (por la responsabilidad y el paquete `auth/`, como el `AuthenticationController` del ejemplo) y no `Token*`, para no confundirlas con `JwtService` ni con los refresh tokens que vendrán.
- **Cómo se resuelve el usuario**: `JwtAuthenticationFilter` valida el token y guarda el id como principal en el `SecurityContext`. `UsuarioActualResolver` lo lee de ahí para los parámetros `@UsuarioActual` y comprueba que el usuario siga existiendo (un token sigue siendo válido aunque el usuario se borre después). Limitación conocida: en los endpoints sin `@UsuarioActual` (p. ej. `GET /usuarios`) no se hace esa comprobación, así que el token de un usuario borrado sigue funcionando ahí hasta que caduca (como mucho 15 minutos; no puede renovarlo porque sus refresh tokens se borran con él). Se acepta en vez de consultar la BD en el filtro en cada petición.
- **Errores 401 en formato Problem Details**: los errores de seguridad ocurren en los filtros, antes de Spring MVC, así que los `@RestControllerAdvice` no los ven. `JwtAuthenticationEntryPoint` los reenvía al `HandlerExceptionResolver` como `NoAutenticadoException`, y así el `ErrorController` sigue siendo el único sitio que da formato al 401.
  - Login fallido: mismo mensaje ("Email o contraseña incorrectos") tanto si el email no existe como si la contraseña es incorrecta, para no revelar qué emails están registrados (enumeración de usuarios).
  - Consecuencia conocida: una ruta inexistente sin token devuelve `401`, no `404`, porque la seguridad se comprueba antes de saber si la ruta existe.
- **Refresh token y logout** (Pablo Collazo, rama `feature/refresh-token`) — 🔄 **propuesta, pendiente de revisar por Pablo Mouriño**. Con un access token de 15 minutos y sin refresh, el usuario tendría que volver a hacer login cada 15 minutos.
  - **Formato**: el refresh token no es un JWT. Es un valor opaco: 32 bytes aleatorios (`SecureRandom`) en Base64URL. Tiene que poder revocarse, y para eso hay que buscarlo en BD de todas formas, así que firmarlo no aporta nada.
  - **Almacenamiento**: tabla `refresh_token` (ver DBML). Se guarda solo el SHA-256 en hex (`token_hash`), nunca el token en claro: si se filtrara la BD, los hashes no servirían para renovar sesiones. Se usa SHA-256 y no BCrypt porque el token ya es aleatorio y largo (no hace falta un hash lento), y así se puede buscar por igualdad con un índice único.
  - Válido 7 días (`chipin.jwt.refresh-ttl`). El access token sigue en 15 minutos.
  - **Transporte: siempre en la cabecera `Refresh-Token`**, igual que el access token va en `Authorization`. Así el login sigue siendo `204` sin body, como en el proyecto de ejemplo, y el cliente envía y recibe el refresh token siempre de la misma forma.
  - **Rutas** (las dos son públicas en `SeguridadConfig`, porque el access token puede haber caducado ya):

    | Petición | Respuesta | Qué hace |
    |---|---|---|
    | `POST /tokens` (login, body con email y contraseña) | `204` + `Authorization: Bearer …` + `Refresh-Token: …` | Igual que ahora, pero además crea un refresh token |
    | `POST /refresh-tokens` con cabecera `Refresh-Token` | `204` + `Authorization` + `Refresh-Token` nuevos | Renueva la sesión **rotando**: revoca el refresh token recibido y crea otro |
    | `DELETE /refresh-tokens` con cabecera `Refresh-Token` | `204` | Logout: revoca ese refresh token |

    - `POST /refresh-tokens` y no `PUT /tokens` ni `/auth/refresh`: sin verbos en la URL, y el `POST` crea un refresh token nuevo (el antiguo se revoca al usarlo). No devuelve `201` + `Location` por lo mismo que el login: el token no se puede consultar con `GET`.
    - El token va en una cabecera y no en el path (`DELETE /refresh-tokens/{token}`), porque las URLs acaban en los logs del servidor y en el historial.
  - **Errores**: `401` (`NoAutenticadoException`) si falta la cabecera o si el token no existe, ha caducado o está revocado. El mensaje es el mismo en todos los casos, para no dar pistas.
  - **Reutilización de un token revocado**: si alguien presenta un refresh token que ya se había rotado, es que dos personas lo tienen, y una de ellas puede ser un atacante. Entonces se revocan **todos** los refresh tokens activos del usuario y se responde `401`, de modo que quien sea tiene que volver a hacer login.
  - **Logout idempotente**: `DELETE /refresh-tokens` responde `204` aunque el token ya estuviera revocado, no exista o haya caducado (`DELETE` es idempotente y así no se revela si un token es válido). Sin cabecera → `401`.
  - El access token no se puede revocar (es sin estado), pero caduca en 15 minutos como mucho. Limitación aceptada.
  - **Borrado de usuario**: `UsuarioService` borra antes sus refresh tokens (`deleteByUsuarioId`), igual que con las alertas de precio, para que no falle la foreign key.
  - Las filas caducadas o revocadas no se borran. Si da tiempo, se limpian en la fase 4, aprovechando el scheduler de precios.
  - Descartados: devolver el refresh token en el body (cambiaría el `204` del login, y el frontend tendría dos formas de recibir tokens) y meterlo en una cookie `HttpOnly` (protege mejor contra XSS, pero obliga a configurar CSRF y `SameSite`, que la API no necesita al no tener estado).
- **Pendiente para el frontend: CORS** (Pablo Collazo, fase 5). Configurarlo en `SeguridadConfig` y exponer las cabeceras `Authorization` y `Refresh-Token` (`Access-Control-Expose-Headers`). Sin eso, el navegador no deja que React lea los tokens de las respuestas `204`. En desarrollo no hace falta gracias al proxy de Vite.

## Convención de nombres

Entidades y columnas **en español**, siguiendo el diagrama de base de datos acordado en equipo: `Usuario`, `Grupo`, `MiembroGrupo`, `Regalo`, `HistorialPrecio`, `AlertaPrecio`, `Aportacion`, `EventoPago`.

## Modelo de datos

Esquema completo (tablas, columnas, tipos y restricciones) en [`docs/modelo-datos.dbml`](./docs/modelo-datos.dbml), que es la fuente de verdad. Se puede visualizar pegándolo en [dbdiagram.io](https://dbdiagram.io).

```
Usuario ──< MiembroGrupo >── Grupo ──(1:1 opcional)── Regalo ──< HistorialPrecio
                                │                          └──< AlertaPrecio >── Usuario
                                └──< Aportacion >── Usuario
                                              └──< EventoPago
```

- **Grupo** es una campaña de bote concreta (tiene su propio `estado`, `fecha_limite`, `codigo_invitacion`), no un círculo de amigos persistente reutilizable — decisión tomada explícitamente al revisar el diagrama, simplifica el modelo.
- **Grupo.importe_objetivo** (obligatorio): la meta del bote. Se guarda en el grupo y no se toma de `Regalo.precio_actual`, porque el regalo es opcional y su precio cambia; así todo grupo tiene meta, tenga regalo o no.
- **Grupo.creador_id** identifica al organizador: es quien confirma o rechaza las aportaciones manuales.
- **MiembroGrupo**: entidad propia (no `@ManyToMany`), por el atributo `cuota_asignada`. Clave primaria compuesta `(grupo_id, usuario_id)`.
- **Regalo**: 1:1 opcional con `Grupo`; el enlace/precio de lo que se quiere comprar.
- **HistorialPrecio** + **AlertaPrecio**: seguimiento de precio del `Regalo`, con aviso configurable por umbral. `AlertaPrecio` guarda `precio_umbral`, si está `activa` y `fecha_disparo`; como máximo una alerta por usuario y regalo.
- **Aportacion**: núcleo transaccional, con estado dual según método de pago:
  - Manual (Bizum/efectivo): `PENDIENTE → MARCADA_PAGADA → CONFIRMADA/RECHAZADA` (autoreporte del pagador + confirmación del organizador).
  - Automático (tarjeta con Stripe Checkout, modo test): reutiliza los mismos estados, `PENDIENTE → CONFIRMADA/RECHAZADA`, pero no los cambia nadie a mano, sino el aviso (webhook) de Stripe. Ver [Pago con tarjeta (Stripe)](#pago-con-tarjeta-stripe).
  - `clave_idempotencia` (única): guarda el header `Idempotency-Key` del `POST`. Si el cliente reintenta con la misma clave, se devuelve la aportación existente en vez de crear otra.
  - El bote de un grupo es la suma de `importe` de sus aportaciones en estado `CONFIRMADA` (también las de tarjeta, que pasan a `CONFIRMADA` al pagarse). No se guarda como columna.
- **EventoPago**: avisos (webhooks) de Stripe ya procesados, con `id_evento_externo` único, para no procesar el mismo aviso dos veces (idempotencia).

### Por qué no Stripe Connect

El caso de uso real implica que organizadores distintos (en grupos distintos) deberían cobrar cada uno a su propia cuenta — eso es exactamente lo que resuelve Stripe Connect, pero implementarlo (onboarding, verificación de identidad por usuario) es desproporcionado para 4,5 créditos. Se documenta como limitación conocida / trabajo futuro; en su lugar, Stripe se implementa en modo test contra una única cuenta como demostración técnica (opcional, si da tiempo), y el flujo manual (Bizum/efectivo) es la vía real de uso.

### Pago con tarjeta (Stripe)

Alcance: solo el pago del miembro al bote, con Stripe Checkout en modo test (tarjeta de prueba `4242 4242 4242 4242`). Sin reembolsos (se harían desde el panel de Stripe, fuera de la app) ni Stripe Connect (ver arriba).

1. **Pagar**: `POST /grupos/{id}/aportaciones` con `metodo: AUTOMATICO` crea la aportación en `PENDIENTE` y una página de pago en Stripe (*Checkout Session*). Su id se guarda en `referenciaExterna` y la respuesta trae `urlPago`, a la que el frontend redirige. La página caduca a los 30 minutos.
2. **Aviso de Stripe (webhook)**: el pago se hace en Stripe, así que el backend no se entera directamente: Stripe avisa con un `POST /webhooks/stripe`. Pagado (`checkout.session.completed` con `payment_status: paid`) → `CONFIRMADA`; caducado (`checkout.session.expired`) → `RECHAZADA`. El resto de avisos se ignoran.
   - Es público (Stripe no tiene token), pero solo se acepta con una firma `Stripe-Signature` válida, calculada con el secreto compartido `whsec_…`; si no, `400`.
   - Es idempotente: Stripe puede repetir un aviso, así que cada aviso procesado se guarda en `EventoPago` y solo se cambian aportaciones en `PENDIENTE`. Un aviso repetido no hace nada y se responde `204` igualmente.
   - La aportación se busca por `referenciaExterna` y no por su id, porque los ids se reinician al recargar la base de datos.
3. **Las de tarjeta no se cambian a mano**: un `PATCH` sobre una aportación `AUTOMATICO` → `409`.

- Todo lo de Stripe está en `pago/StripeService` (`crearPago` y `procesarAviso`); `AportacionService` solo lo llama al crear una aportación con tarjeta. En los tests de aportación se simula con `@MockitoBean`, y el webhook se prueba de punta a punta con avisos firmados con un secreto de prueba (`WebhookStripeIntegracionTest`), sin red.
- Configuración: `STRIPE_SECRET_KEY` (`sk_test_…`) y `STRIPE_WEBHOOK_SECRET` (`whsec_…`) en el `.env`, que no se sube al repo. Sin ellas la app arranca, pero el pago con tarjeta da `503`.
- En local, Stripe no puede llamar a `localhost`: `stripe listen --events checkout.session.completed,checkout.session.expired --forward-to localhost:8080/webhooks/stripe` recibe los avisos y los reenvía al backend (y da el `whsec_…`).

### Reglas de grupos

- **Visibilidad**: un grupo (y sus miembros) solo lo ven sus miembros; cualquier otro usuario recibe `403`. Orden de comprobación `404` → `403`. Para unirse no hace falta verlo: se entra con el código de invitación.
- **Mis grupos**: `GET /usuarios/{id}/grupos`, con `403` si `id` no es el usuario del token (mismo criterio que `PUT`/`PATCH`/`DELETE /usuarios/{id}`). Es un subrecurso del usuario, no un filtro, por eso va en el path. Sustituye al `GET /grupos?usuarioId=` previsto al principio.
- **Salir y expulsar**: un único `DELETE /grupos/{id}/miembros/{usuarioId}`.
  - Si `usuarioId` es el del token, el usuario se sale.
  - Si quien llama es el creador, expulsa a ese miembro.
  - En otro caso, `403`.
  - El creador no puede salirse → `409` (dejaría el grupo sin organizador).
  - Un miembro con aportaciones en ese grupo (en cualquier estado, también rechazadas) no puede salir ni ser expulsado → `409`, por coherencia con el borrado de usuarios.
- **Estados** (`ABIERTO`, `CERRADO`, `COMPLETADO`): los cambia el creador a mano con `PATCH /grupos/{id}`; nada cambia solo, ni siquiera al alcanzar `importe_objetivo` (decidir qué pasa con las aportaciones pendientes complicaría el modelo).
  - Solo avanzan, `ABIERTO` → `CERRADO` → `COMPLETADO`, sin saltos ni vuelta atrás; `COMPLETADO` es final. Cualquier otra transición → `409`. Dejar el mismo estado no es una transición. Las reglas están en `EstadoGrupo.puedePasarA`.
  - `ABIERTO` acepta miembros y aportaciones nuevos; `CERRADO` no acepta ninguno de los dos (unirse o aportar → `409`), pero las aportaciones que había se pueden seguir marcando, confirmando o rechazando. `COMPLETADO` es el cierre definitivo: ya no cambia nada.
  - Para pasar a `COMPLETADO` no puede quedar ninguna aportación `PENDIENTE` ni `MARCADA_PAGADA` (`EstadoAportacion.SIN_RESOLVER`) → si no, `409`. Si se permitiera, quedarían sin resolver para siempre.
  - Se eliminó `CANCELADO`, que estaba en el modelo inicial.
- **`PATCH /grupos/{id}`** (JSON Patch): solo el creador (`403` si no). Admite `/nombre`, `/descripcion`, `/importeObjetivo`, `/fechaLimite`, `/personasPrevistas` y `/estado`; cualquier otra ruta → `400`. Orden de comprobación `404` → `403` → `400` → `409` (transición) → `409` (aportaciones sin resolver).
  - `estado` es de solo lectura en `GrupoDTO` (no se manda al crear), así que se lee aparte del documento parcheado; `null` o un valor que no existe → `400`.
  - `fechaLimite` (`@FutureOrPresent`) solo se valida si el patch la cambia: una fecha que ya pasó no debe impedir cambiar, por ejemplo, el nombre.
- **Objetivo opcional**: `importe_objetivo` ya no es obligatorio. Si no se pone, la meta del grupo es el precio actual de su regalo, que sigue al precio cuando cambia; `GrupoDTO.objetivo` (solo lectura) da la meta que vale en cada momento, o `null` si no hay ni importe ni precio. Así, para un regalo, nadie tiene que inventarse una cantidad que luego no cuadra. El NOT NULL de la columna lo quita `sql/esquema.sql`, porque `ddl-auto=update` no quita restricciones. En "mis grupos" el precio de los regalos se saca en una sola consulta (`RegaloRepository.preciosPorGrupo`), como los totales.
- **Personas previstas** (`personas_previstas`, opcional, entero de 1 a 1000): cuántos espera el creador que pongan dinero. La parte orientativa de cada uno es `objetivo / personas_previstas`, que el frontend calcula (redondeando al céntimo hacia arriba, para que entre todos se llegue) y propone al apuntar una aportación. No limita quién se une ni obliga a aportar justo eso. Se pone al crear el grupo o con `PATCH`.
- **Cuota asignada**: `PATCH /grupos/{id}/miembros/{usuarioId}` (JSON Patch), solo el creador. Solo admite `/cuotaAsignada`: con `replace` debe ser positiva, y con `remove` se quita (queda `null`). Si un miembro tiene cuota, sustituye para él a la parte de `personas_previstas`. Orden `404` (grupo) → `403` (no miembro) → `404` (miembro) → `403` (no creador) → `400`.
- **Total recaudado**: campo `totalRecaudado` en `GrupoDTO`, calculado con una consulta `SUM` sobre las aportaciones `CONFIRMADA` (`AportacionRepository.sumarConfirmadas`). No se guarda como columna ni tiene endpoint propio: el frontend siempre lo muestra junto al grupo.
  - En mis grupos se calculan los totales de toda la página en una sola consulta agrupada (`sumarConfirmadasPorGrupo`), en vez de una por grupo (problema N+1). Los grupos sin aportaciones confirmadas no salen en esa consulta: su total es `0`.

### Reglas de aportaciones

- **Rutas**: `/grupos/{id}/aportaciones` (`POST` y `GET` paginado) y `/grupos/{id}/aportaciones/{aportacionId}` (`GET` y `PATCH`). No hay `PUT` ni `DELETE`: una aportación forma parte del historial del bote, y si es errónea el creador la rechaza.
- **Visibilidad**: todos los miembros ven todas las aportaciones del grupo; cualquier otro usuario, `403`. Orden `404` (grupo) → `403` → `404` (aportación). Una aportación de otro grupo da `404` aunque exista (`findByIdAndGrupoId`).
- **Listado**: paginado con `page`, `size` y `sort` (por defecto `-fechaCreacion`, las más recientes primero), igual que mis grupos.
- **Crear** (`POST`): quien aporta es el usuario del token, y la aportación empieza en `PENDIENTE`.
  - `MANUAL` (Bizum o efectivo) o `AUTOMATICO` (tarjeta con Stripe). Con `AUTOMATICO` la respuesta trae `urlPago`; si Stripe no está configurado o no responde → `503` y no se crea nada.
  - `importe` positivo (como mucho 8 enteros y 2 decimales). No tiene que coincidir con la cuota asignada, y un miembro puede aportar varias veces.
  - Solo con el grupo `ABIERTO`; si no, `409`.
  - Orden `404` → `403` → `400` → clave de idempotencia → `409` (grupo no abierto).
  - `201` + `Location` si se crea; `200` si es un reintento. El servicio devuelve `AportacionService.ResultadoCrear` para que el controller sepa cuál de los dos, como `ResultadoGuardar` en regalo.
- **`Idempotency-Key`**: cabecera obligatoria (`400` si falta, está vacía o pasa de 64 caracteres, el tamaño de la columna).
  - Misma clave, mismo usuario y mismo grupo → `200` con la aportación existente, sin crear otra. Se comprueba antes que el estado del grupo: si el grupo se cerró después, el reintento sigue devolviendo la original.
  - Clave ya usada por otro usuario o en otro grupo → `409`.
  - Limitación conocida: si llegan a la vez dos peticiones con la misma clave, ninguna ve a la otra y la segunda choca con el `unique` de la columna → `500`. La aportación nunca se duplica; solo se pierde el `200` en ese caso. Resolverlo (capturar la violación y volver a leer) no compensa para el alcance del proyecto.
- **Cambiar el estado** (`PATCH`, JSON Patch): solo admite `/estado`; otra ruta, `null` o un estado que no existe → `400`.
  - Marcarla como pagada solo puede quien aporta; confirmarla o rechazarla, solo el creador del grupo. Si no → `403`.
  - Transiciones: `PENDIENTE` → `MARCADA_PAGADA` → `CONFIRMADA` o `RECHAZADA`, que son finales. Cualquier otra → `409`. Dejar el mismo estado no es una transición (`200` sin cambios). Las reglas están en `EstadoAportacion.puedePasarA`.
  - Con el grupo `CERRADO` sí se puede: cerrar solo impide aportaciones nuevas, y las que había se terminan de gestionar. Con el grupo `COMPLETADO` → `409`. Como un grupo solo se completa con todas sus aportaciones resueltas, este `409` es una salvaguarda (la transición ya sería inválida), pero da un mensaje más claro.
  - `fechaMarcadoPagado` se pone al marcarla como pagada, y `fechaConfirmacion` solo al confirmarla (una rechazada no la tiene).
  - Las de tarjeta (`AUTOMATICO`) no se cambian con `PATCH` → `409`: las confirma o rechaza el aviso de Stripe.
  - Orden `404` (grupo) → `403` (no miembro) → `404` (aportación) → `400` → `409` (con tarjeta) → `403` (rol) → `409`.
- **Dependencias**: `AportacionService` usa `GrupoService.buscarComoMiembro` (que el grupo exista y el usuario sea miembro) en vez de repetir esas comprobaciones. En sentido contrario solo se usa `AportacionRepository`: desde `GrupoService` (total recaudado y `409` al salir) y desde `UsuarioService` (`409` al borrar).
- **Datos de prueba**: `aportaciones.sql` crea 4 aportaciones de John en el grupo 1, una por estado (total recaudado: 30 €). Ninguna es de Jane ni de Alice, porque los tests y `usuarios.http` las sacan del grupo o las borran, y una aportación lo impediría.

### Reglas del regalo

- **Rutas**: el regalo es un subrecurso singular del grupo (`/grupos/{id}/regalo`, sin id propio, porque un grupo tiene como mucho uno). Historial y alertas cuelgan de él: `/grupos/{id}/regalo/historial-precios` y `/grupos/{id}/regalo/alertas-precio[/{alertaId}]`.
- **Permisos**: lo ven los miembros del grupo (`403` si no); solo lo crea, modifica o borra el **creador** del grupo. Orden de comprobación `404` (grupo) → `403` → `404` (regalo).
- **`PUT` crea o sustituye**: como el regalo no tiene id propio, no hay `POST`. Si el grupo no tenía regalo, `201` + `Location`; si ya tenía, `200`. Es sustitución completa: los campos que no se mandan quedan a `null` (y `moneda` a `EUR`).
- **Historial de precios**:
  - Se añade una fila **solo cuando el precio cambia** y el nuevo no es `null`. Se compara con `compareTo`, no con `equals`, para que `80` y `80.00` cuenten como el mismo precio.
  - `fecha_ultima_actualizacion` del regalo y la fecha de la fila son el mismo instante.
  - Solo lectura para el cliente (`GET`, ordenado del más antiguo al más reciente). Lo escribe el servidor: el `PUT` del regalo y el [scheduler de precios](#scheduler-de-precios). Los dos pasan por el mismo método privado (`RegaloService.aplicarPrecio`), que compara el precio, actualiza la fecha, añade la fila y dispara las alertas, así que la regla está en un solo sitio.
- **Alertas de precio**:
  - Cada usuario ve y gestiona **solo las suyas**: el `GET` de la colección devuelve las del usuario del token (`200 []` si no tiene) y tocar la de otro da `403`. Para crearla hay que ser miembro del grupo.
  - **Una por usuario y regalo** (`UNIQUE (regalo_id, usuario_id)`): un segundo `POST` → `409`; para cambiarla se usa `PUT`. Se comprueba antes de insertar para devolver un `409` propio en vez del error de la base de datos.
  - Una alerta de otro regalo da `404` aunque exista: se busca por id **y** regalo (`findByIdAndRegaloId`).
  - **Al salir o ser expulsado** del grupo se borran sus alertas de ese regalo (`deleteByUsuarioIdAndRegaloGrupoId`), igual que al borrar el usuario: fuera del grupo no podría verlas ni borrarlas, seguirían disparándose sin que nadie las viera y, si volviera a unirse, la antigua le impediría crear otra.
  - `usuarioId`, `regaloId`, fechas e `id` son de solo lectura en el DTO: el usuario sale siempre del token.
  - `activa` es opcional y por defecto `true`. El `PUT` sustituye umbral y `activa`, y reinicia `fecha_disparo` a `null`: reconfigurarla significa que el aviso anterior ya no vale y puede volver a dispararse.
  - **Cuándo salta** (se rellena `fecha_disparo`; no hay notificaciones, el usuario lo ve en el `GET` de sus alertas y queda en el log): si está activa, no había saltado ya y el precio es **menor o igual** que el umbral. Se comprueba en dos momentos:
    - **Al cambiar el precio** del regalo, sea por el `PUT` del organizador o por el scheduler. Solo cuando el precio cambia, igual que el historial.
    - **Al crear o modificar la alerta**: si el precio actual ya cumple, salta en ese momento. Si no, una alerta configurada con el precio ya por debajo no avisaría hasta que el precio volviera a cambiar.
  - Una vez disparada no vuelve a saltar, aunque el precio siga bajando, hasta que el usuario la reconfigure con `PUT`.
  - Sin `PATCH`: con dos campos editables basta el `PUT`.
- **Borrado del regalo**: se borran antes sus alertas y su historial, en la misma transacción (borrado en cascada a mano, como con los usuarios).

### Scheduler de precios

Fase 4 (Pablo Collazo, rama `feature/scheduler-precios`). Actualiza solo el precio de los regalos enlazados y dispara las alertas.

- **Cuándo**: una vez al día, a las 9:00 (`chipin.precios.cron=0 0 9 * * *`, con `@Scheduled(cron = ...)` y `@EnableScheduling` en `config/SchedulingConfig`). Diario porque los botes duran poco y el plan gratuito de la API tiene créditos limitados. Se usa `cron` y no `fixedDelay` para que la hora no dependa de cuándo arrancó la app. Para la demo se cambia sin tocar el fichero: `./gradlew bootRun --args="--chipin.precios.cron='0 * * * * *'"` (las comillas internas hacen falta, porque Gradle separa `--args` por espacios).
- **Qué regalos**: solo los de grupos `ABIERTO` (`RegaloService.buscarRegalosParaActualizar`). En un grupo cerrado o completado el regalo ya no se va a comprar, y consultarlo gastaría créditos.
- **Piezas**:
  - `ActualizadorPrecios`: el `@Scheduled`. Es un punto de entrada, como un controller pero disparado por el reloj, así que solo usa servicios (`RegaloService` y `ProveedorPrecios`), nunca repositorios.
  - `RegaloService.actualizarPrecio(regaloId, precio)`: `@Transactional`, **una transacción por regalo**. Si uno falla (red, error de la API, URL rara), `ActualizadorPrecios` lo registra con `warn` y sigue con el resto sin deshacer lo ya guardado. Por eso el bucle está fuera del servicio: `@Transactional` no se aplica a las llamadas dentro de la misma clase.
  - `ProveedorPrecios`: interfaz con `Optional<FichaProducto> consultar(Regalo)`; la ficha trae nombre, imagen y precio, y cualquiera puede ser `null`. Vacío, o sin precio, significa "no hay precio que consultar" (URL no soportada, sin oferta) y el regalo se salta; un fallo de la consulta es una excepción, para que el log diga el motivo real. El scheduler nunca llama a `actualizarPrecio` con `null`, así que un fallo de la API nunca borra un precio.
- **Precio inicial al enlazar el regalo**: si `PUT /grupos/{id}/regalo` no trae `precioActual` y el enlace es nuevo (regalo creado o URL distinta), `RegaloService.guardar` pregunta a la tienda en ese momento: el precio inicial, y también el nombre y la imagen si no se enviaron. Si es el mismo enlace, conserva el precio que tenía (cambiar solo el nombre no borra el precio). Un precio en el body manda siempre. Si la tienda falla, el regalo se guarda sin precio y el actualizador lo reintenta cada mañana. El frontend ya no pide el precio: lo pone la tienda.
- **Proveedores** (se elige con `chipin.precios.proveedor` y `@ConditionalOnProperty`):
  - `simulado` (por defecto): no consulta nada. Al enlazar da un precio inicial entre 20 y 150 € (siempre el mismo para la misma URL) y no da nombre; después varía el precio actual ±5 % y, una de cada cinco veces, lo baja un 20–30 % para que salten alertas en la demo. Sirve también de respaldo si la API falla.
  - `kwery`: precio real de Amazon con la API de [kwery](https://docs.kwery.co/sources/amazon) (el profesor permitió usar una API externa). `POST https://api.kwery.co/job` con `{"source":"amazon","country":"es","key":"asin","values":[asin],"wait":true}` y `Authorization: Bearer <key>`; el precio es `results[0].content.buybox.price` (el del vendedor principal, en nuevo; no `price_min`, que puede ser de segunda mano); el nombre, `content.name`, y la imagen, `content.image_url`. El ASIN se saca de la URL (`/dp/` o `/gp/product/` + 10 caracteres). Kwery devuelve sus errores de validación con HTTP 200 y `"error": true`, así que se comprueban a mano; si la moneda no coincide con la del regalo, se salta el precio (el nombre y la imagen sí valen).
- **API key fuera del repo**: `chipin.precios.kwery.api-key=${KWERY_API_KEY:}`. Se lee de la variable de entorno o de un fichero `.env` local (`spring.config.import=optional:file:.env[.properties]`), que está en `.gitignore`. Sin key, la app no arranca en modo `kwery`; en modo `simulado` no hace falta.
- **Limitaciones conocidas**:
  - Solo Amazon España (`chipin.precios.kwery.pais=es`). Kwery tiene más fuentes (eBay, AliExpress…), pero cada una identifica el producto de forma distinta, y las de comparadores (Google Shopping, Klarna) darían el precio más bajo de muchas tiendas, no el del enlace. Los regalos de otras tiendas se quedan sin precio con `kwery` (por API se puede seguir mandando a mano); el frontend saca el nombre del propio enlace. Añadir una fuente solo toca `ProveedorPreciosKwery`.
  - Los tests no prueban el proveedor de kwery (dependería de la red y gastaría créditos); se probó a mano con un producto real. Sí están probados `actualizarPrecio` y el disparo de alertas.

### Modificación y borrado de usuarios

- **Solo sobre uno mismo**: `PUT`, `PATCH` y `DELETE /usuarios/{id}` exigen que `id` sea el usuario del token; si no, `403` (`SinPermisoException`). El orden de comprobación es `404` → `403` → `409`.
- **`PUT` es sustitución completa**: nombre, email y contraseña son obligatorios (la contraseña se vuelve a hashear). Para cambiar solo algún campo está el `PATCH`. El email no puede coincidir con el de **otro** usuario (`existsByEmailAndIdNot`), pero sí mantenerse el propio.
- **`PATCH`** (JSON Patch): solo admite `/nombre`, `/email` y `/password`; cualquier otra ruta (`/id`, `/fechaRegistro`…) da `400`. El JSON del usuario no lleva la contraseña (`WRITE_ONLY`), así que solo cambia si el patch la añade (`add /password`; `replace` da `400` porque el campo no existe en el documento), y entonces se hashea; si no, se mantiene la actual. Como no hay `@Valid` sobre el body, el resultado se valida a mano con el `Validator` de Jakarta (nombre, email y, si viene, la contraseña): `400` si queda inválido. Email duplicado → `409`, igual que en el `PUT`.
- **Borrado**:
  - Si el usuario es **creador** de algún grupo → `409` (`UsuarioConGruposException`). El creador es quien confirma las aportaciones; borrarlo dejaría botes de otras personas sin organizador.
  - Si solo es **miembro**, se borran primero sus alertas de precio y sus filas de `miembro_grupo`, y después el usuario, en una misma transacción (`@Transactional`). Así no falla por la foreign key.
  - Descartados: el borrado en cascada (haría desaparecer grupos y aportaciones de otras personas) y el borrado lógico (`activo`/`fecha_baja`), que obligaría a cambiar el esquema y a filtrar en todas las consultas. Es demasiado para el alcance del proyecto.
  - Si tiene **aportaciones** → `409`, igual que con los creadores: borrarlas cambiaría el bote de otras personas. La comprobación la añade Pablo Collazo en `UsuarioService` cuando se fusione `feature/aportacion`.
  - Consecuencia: `usuario/` depende de `GrupoRepository`, `MiembroGrupoRepository`, `AlertaPrecioRepository` y `AportacionRepository` (`existsByCreadorId`, `deleteByUsuarioId`, `existsByUsuarioId`).
- Un token sigue siendo válido aunque su usuario se haya borrado, pero `UsuarioActualResolver` lo rechaza con `401` (ver Autenticación).

### JSON Patch

- Los `PATCH` usan JSON Patch (RFC 6902): body con una lista de operaciones y `Content-Type: application/json-patch+json` (con `application/json` → `415`).
- Implementación propia en `patch/` (`JsonPatch`, `OperacionPatch`, `TipoOperacionPatch`, `PatchInvalidoException`), como en el proyecto de ejemplo de la asignatura, pero reducida a lo que necesita ChipIn:
  - Solo `add`, `remove` y `replace`. `move`, `copy` y `test` no se admiten (`400` al leer el body). Limitación consciente: los recursos son objetos planos y basta con esas tres.
  - Solo campos de primer nivel (`/nombre`); rutas anidadas o de arrays → `400`.
  - `replace` y `remove` exigen que el campo exista; `add` y `replace` exigen `value`.
- Uso desde un servicio: convertir el DTO a `ObjectNode` con el `JsonMapper`, aplicar `JsonPatch.aplicar`, convertir de vuelta al DTO, y validar. Cada servicio decide qué rutas son modificables (lista blanca), para que no se pueda tocar `id`, fechas o campos que gestiona el servidor. Ejemplo: `UsuarioService.patch`.
- Se usa en `UsuarioService.patch`, `GrupoService.patchGrupo`, `GrupoService.patchMiembro` y `AportacionService.patch`.

## Reglas de diseño REST (Tema 3 de la asignatura)

- URLs en minúsculas, con guiones, sin verbos, sin barra final. Colecciones en plural (`/grupos`, `/aportaciones`); filtros en query string, nunca en el path.
- Verbos HTTP con semántica correcta: `GET` seguro/idempotente; `POST` crea (no idempotente, con idempotency key para operaciones sensibles como aportaciones); `PUT` reemplazo completo; `PATCH` con formato JSON Patch para cambios parciales; `DELETE` idempotente.
- Códigos de estado específicos: `201` + header `Location` al crear; `204` tras `DELETE`; `404` solo si el recurso no existe (una búsqueda sin resultados es `200` + `[]`, nunca `404`); `401` (no autenticado) vs `403` (sin permiso) diferenciados.
- Errores en formato **RFC 7807** ("Problem Details") en el `GlobalExceptionHandler`.
- **Listados paginados** (`/usuarios`, `/usuarios/{id}/grupos`, `/grupos/{id}/aportaciones`): `page` ≥ 0 y `size` entre 1 y 100. `sort` solo admite los campos que permite cada controller (`-` delante, descendente); cualquier otro → `400` (`OrdenacionNoValidaException`). Sin esa lista, un campo desconocido daba `500` y se podía ordenar por campos internos como `passwordHash`. Estas comprobaciones van antes que las de permisos: si la petición está mal formada, `400`.

## Flujo de trabajo en equipo

- Commits en formato **Conventional Commits** (`feat:`, `fix:`, `chore:`, `docs:`, `test:`, `refactor:`).
- Núcleo (`usuario/`, `grupo/`) se construye primero, junto, porque lo necesita todo lo demás.
- A partir de ahí, ramas en paralelo por feature (`feature/regalo`, `feature/aportacion`), cada una cerrada con un Pull Request revisado por el otro antes de mergear a `main`.

## Reparto de la fase 2

Repartido según quién conoce mejor el código del que depende cada rama, y equilibrado con la ampliación de la fase 4.

| Rama | Responsable | Contenido | Ampliación (fase 4) |
|---|---|---|---|
| `feature/aportacion` | Pablo Mouriño (`Pablomou6`) | `Aportacion`, `MetodoPago`, `EstadoAportacion`; `POST /grupos/{id}/aportaciones` con `Idempotency-Key`; flujo manual por `PATCH` con transiciones validadas; total del bote calculado | ✅ Stripe Checkout en modo test, webhook y `EventoPago` (rama `feature/stripe`) |
| `feature/regalo` ✅ | Pablo Collazo (`pablocoollazo`) | `Regalo` (`PUT/GET/DELETE /grupos/{id}/regalo`), `HistorialPrecio` (`GET .../regalo/historial-precios`), `AlertaPrecio` (CRUD, una por usuario y regalo). Ver [Reglas del regalo](#reglas-del-regalo) | Scheduler que actualiza precios y dispara alertas |

El autor de grupo hace aportación porque esta depende de `Grupo`/`MiembroGrupo` (pertenencia, estado `ABIERTO`, creador como confirmador). Regalo solo necesita que el grupo exista.

Cada rama incluye su fichero `.http` y tests de integración de su servicio.

### Paso previo: convenciones comunes (Pablo Collazo) ✅ Hecho

- **Usuario que hace la petición**: se obtiene del JWT (ver [Autenticación](#autenticación-spring-security--jwt)), en vez de mandar `usuarioId`/`creadorId` en el body. Inicialmente era la cabecera provisional `X-Usuario-Id`, ya sustituida.
  - Uso: en un endpoint que necesite saber quién llama, se añade un parámetro `@UsuarioActual Long usuarioId`. Si el endpoint no lo necesita, no se pone.
  - `401` si no hay token, no es válido o su usuario ya no existe. El `403` lo lanza cada servicio con `SinPermisoException` (p. ej. alguien que no es el creador intenta confirmar una aportación).
- **Errores**: un `@RestControllerAdvice` por feature (ver Arquitectura). Las ramas nuevas añaden el suyo: `regalo/RegaloErrorHandler`, `aportacion/AportacionErrorHandler`.
- **Datos de prueba**: `src/main/resources/sql/` (`usuarios.sql`, `grupos.sql`), cargados en cada arranque tras vaciar las tablas. Usuarios 1–3 con contraseña `1234`; grupo 1 con código `DEMO2026`, miembros 1 y 2 (el 3 queda libre para probar a unirse). Cada feature añade su fichero y lo registra en `spring.sql.init.data-locations`, en orden de dependencias.
- **Peticiones de ejemplo**: `src/test/http/`, un `.http` por feature. Primero se ejecuta el login de `tokens.http`, que guarda el token en `{{token}}`; las peticiones protegidas lo mandan con `Authorization: {{token}}`.

### Flecos de la fase 1

| Responsable | Pendiente |
|---|---|
| Pablo Mouriño | ✅ Grupo (rama `feature/grupo-flecos`, PR #15, ver [Reglas de grupos](#reglas-de-grupos)): visibilidad solo para miembros, `GET /usuarios/{id}/grupos` (mis grupos), `PATCH /grupos/{id}` (JSON Patch, incluido cambio de `estado`), `DELETE /grupos/{id}/miembros/{usuarioId}` (salir o expulsar), asignar `cuota_asignada`; el `Location` de unirse debe apuntar al miembro creado, no a la colección; usar `@UsuarioActual` en `POST /grupos` y `POST /miembros` (quitar `creadorId`/`usuarioId` del body); issue #7 (`fechaUnion` a `null` al unirse) |
| Pablo Collazo | Usuario: ~~`PUT`~~, ~~`DELETE`~~ (rama `feature/usuario-crud`) y ~~`PATCH /usuarios/{id}`~~ con la utilidad compartida de JSON Patch (rama `feature/usuario-patch`) ✅, con tests |

### Resto de fases

| Fase | Pablo Mouriño | Pablo Collazo |
|---|---|---|
| 2. Tras `feature/aportacion` | `totalRecaudado` en `GrupoDTO` (dentro de su rama) | `409` al borrar un usuario con aportaciones; refresh token y logout |
| 3. Tests y Swagger | Grupo y aportación; Swagger de sus controllers | Usuario, regalo y autenticación (`POST /tokens` correcto/incorrecto; 401 sin token / token inválido / usuario borrado; 200 con token válido); Swagger de sus controllers |
| 4. Ampliación | Opcional, si da tiempo: Stripe Checkout test, webhooks, `EventoPago` | Scheduler de precios y alertas |
| 5. Frontend | Entre los dos | Entre los dos; CORS |

## Roadmap

| Fase | Contenido | Estado |
|---|---|---|
| 0. Base | Proyecto Spring Boot + Postgres | ✅ Hecho |
| 1. Núcleo | `Usuario`, `Grupo`, `EstadoGrupo`, `MiembroGrupo` | ✅ Hecho (PRs #2–#6; flecos en #11, #12 y #15) |
| 2. Regalo + Aportación | En paralelo, 2 ramas (ver reparto) | ✅ Hecho: `feature/regalo` (con `RegaloServiceTest` y `AlertaPrecioServiceTest`) y `feature/aportacion` (con `AportacionServiceTest`, ver [Reglas de aportaciones](#reglas-de-aportaciones)); refresh token y logout (#16) |
| 3. Testing y pulido | Tests unitarios e integración; documentación de la API con Swagger/OpenAPI | ✅ Hecho: Swagger (#17, #18, #21) y tests de autenticación de extremo a extremo con MockMvc (`AutenticacionIntegracionTest`: login, 401 sin token / token inválido, caducado, de otra clave o de usuario borrado, 403 frente a 401, refresh y logout) |
| 4. Ampliación | Scheduler de precios; Stripe Checkout test (opcional, si da tiempo) | ✅ Scheduler hecho (`feature/scheduler-precios`, ver [Scheduler de precios](#scheduler-de-precios)) y pago con tarjeta con Stripe (`feature/stripe`, ver [Pago con tarjeta (Stripe)](#pago-con-tarjeta-stripe)) |
| 5. Frontend | React, con ayuda de herramientas de IA (ver Arquitectura); requiere CORS en el backend | 🔲 Pendiente |
