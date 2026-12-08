package com.chipin.grupo;

import com.chipin.aportacion.AportacionRepository;
import com.chipin.aportacion.EstadoAportacion;
import com.chipin.aportacion.TotalRecaudado;
import com.chipin.auth.SinPermisoException;
import com.chipin.patch.JsonPatch;
import com.chipin.patch.OperacionPatch;
import com.chipin.patch.PatchInvalidoException;
import com.chipin.regalo.AlertaPrecioRepository;
import com.chipin.regalo.PrecioRegalo;
import com.chipin.regalo.Regalo;
import com.chipin.regalo.RegaloRepository;
import com.chipin.usuario.Usuario;
import com.chipin.usuario.UsuarioNoEncontradoException;
import com.chipin.usuario.UsuarioRepository;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@NullMarked
public class GrupoService {
    // Vamos a especificar el alfabeto para eliminar I/1 y 0/O
    private static final String ALFABETO_CODIGO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int LONGITUD_CODIGO = 8;
    // SecureRandom para generar el código único de forma segura
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Set<String> CAMPOS_MODIFICABLES_MIEMBRO = Set.of("/cuotaAsignada");
    private static final Set<String> CAMPOS_MODIFICABLES_GRUPO =
            Set.of("/nombre", "/descripcion", "/importeObjetivo", "/fechaLimite", "/estado", "/personasPrevistas");

    private final GrupoRepository grupoRepository;
    private final MiembroGrupoRepository miembroGrupoRepository;
    private final UsuarioRepository usuarioRepository;
    private final JsonMapper jsonMapper;
    private final Validator validator;
    private final AportacionRepository aportacionRepository;
    private final RegaloRepository regaloRepository;
    private final AlertaPrecioRepository alertaPrecioRepository;

    // Constructor del servicio
    @Autowired
    public GrupoService(
            GrupoRepository grupoRepository,
            MiembroGrupoRepository miembroGrupoRepository,
            UsuarioRepository usuarioRepository,
            JsonMapper jsonMapper,
            Validator validator,
            AportacionRepository aportacionRepository,
            RegaloRepository regaloRepository,
            AlertaPrecioRepository alertaPrecioRepository) {
        this.grupoRepository = grupoRepository;
        this.miembroGrupoRepository = miembroGrupoRepository;
        this.usuarioRepository = usuarioRepository;
        this.jsonMapper = jsonMapper;
        this.validator = validator;
        this.aportacionRepository = aportacionRepository;
        this.regaloRepository = regaloRepository;
        this.alertaPrecioRepository = alertaPrecioRepository;
    }

    // Precio del regalo del grupo, para su objetivo cuando no tiene importeObjetivo (si lo tiene, no hace falta
    // buscarlo)
    private @Nullable BigDecimal precioRegalo(Grupo grupo) {
        if (grupo.getImporteObjetivo() != null) {
            return null;
        }
        return regaloRepository
                .findByGrupoId(grupo.getId())
                .map(Regalo::getPrecioActual)
                .orElse(null);
    }

    // Buscamos un usuario por el id
    private Usuario buscarUsuario(Long id) throws UsuarioNoEncontradoException {
        return usuarioRepository.findById(id).orElseThrow(() -> new UsuarioNoEncontradoException(id));
    }

    // Función que genera el código único de invitación
    private String generarCodigoUnico() {
        String codigo;
        do {
            StringBuilder sb = new StringBuilder(LONGITUD_CODIGO);
            for (int i = 0; i < LONGITUD_CODIGO; i++) {
                sb.append(ALFABETO_CODIGO.charAt(RANDOM.nextInt(ALFABETO_CODIGO.length())));
            }
            codigo = sb.toString();
        } while (grupoRepository.existsByCodigoInvitacion(codigo));
        return codigo;
    }

    // Función que comprueba si el usuario que hace la petición es miembro o no
    private void comprobarMiembro(Long grupoId, Long usuarioActual) throws SinPermisoException {
        if (!miembroGrupoRepository.existsById(new MiembroGrupoId(grupoId, usuarioActual))) {
            throw new SinPermisoException("No eres miembro de este grupo");
        }
    }

    // Función que usaremos para validar la cuota asignada/modificada
    private void validarCuota(MiembroDTO miembroDTO) throws PatchInvalidoException {
        // Comprobamos las restricciones de @Positive y @Digits de la cuota antes de seguir
        Set<ConstraintViolation<MiembroDTO>> errores = validator.validateProperty(miembroDTO, "cuotaAsignada");
        if (!errores.isEmpty()) {
            // Lanzamos una excepción con todos los errores encontrados en la cuota
            throw new PatchInvalidoException(errores.stream()
                    .map(error -> error.getPropertyPath() + ": " + error.getMessage())
                    .sorted()
                    .collect(Collectors.joining("; ")));
        }
    }

    // Función que nos permite validar las modificaciones de un grupo
    private void validarGrupo(GrupoDTO grupoDTO, List<OperacionPatch> operaciones) throws PatchInvalidoException {
        Set<ConstraintViolation<GrupoDTO>> errores = new HashSet<>();
        // Comprobamos las restricciones de nombre, descripcion e importeObjetivo
        errores.addAll(validator.validateProperty(grupoDTO, "nombre"));
        errores.addAll(validator.validateProperty(grupoDTO, "descripcion"));
        errores.addAll(validator.validateProperty(grupoDTO, "importeObjetivo"));
        errores.addAll(validator.validateProperty(grupoDTO, "personasPrevistas"));

        // Solo validamos la fecha límite si se modifica
        // Esto se debe a que si se quiere modificar el grupo pasada la fecha límite, y esta no se toca,
        // Al validarla siempre aunque no se cambie, se le aplicaría el PresentOrFuture y da error
        if (operaciones.stream().anyMatch(op -> "/fechaLimite".equals(op.path()))) {
            errores.addAll(validator.validateProperty(grupoDTO, "fechaLimite"));
        }
        // Si hay algún error en las restricciones, los lanzamos todos juntos
        if (!errores.isEmpty()) {
            throw new PatchInvalidoException(errores.stream()
                    .map(error -> error.getPropertyPath() + ": " + error.getMessage())
                    .sorted()
                    .collect(Collectors.joining("; ")));
        }
    }

    // Sin Transactional ya que se usa desde otros métodos con su propia transacción.
    // Para aportación; devuelve el grupo si existe (404 si no) y si el usuario es miembro (403 si no)
    public Grupo buscarComoMiembro(Long grupoId, Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException {
        // Recuperamos el grupo y comprobamos su pertenencia
        Grupo grupo = grupoRepository.findById(grupoId).orElseThrow(() -> new GrupoNoEncontradoException(grupoId));
        comprobarMiembro(grupoId, usuarioActual);

        // Devolvemos el grupo al que pertenece (el consultado)
        return grupo;
    }

    // Get de un DTO del grupo a partir del id del mismo
    @Transactional(readOnly = true)
    public GrupoDTO get(Long grupoId, Long usuarioActual) throws GrupoNoEncontradoException, SinPermisoException {
        // Comprobamos que el grupo exista
        Grupo grupo = grupoRepository.findById(grupoId).orElseThrow(() -> new GrupoNoEncontradoException(grupoId));

        // Comprobamos que sea miembro del grupo para que pueda verlo
        comprobarMiembro(grupoId, usuarioActual);

        // El objeto grupo devuelto por findById se introduce como argmento en el from de GrupoDTO
        return GrupoDTO.from(grupo, aportacionRepository.sumarConfirmadas(grupoId), precioRegalo(grupo));
    }

    // Función para la creación del grupo
    @Transactional(rollbackFor = Exception.class)
    public GrupoDTO create(GrupoDTO dto, Long creadorId) throws UsuarioNoEncontradoException {
        Usuario creador = buscarUsuario(creadorId);

        Grupo grupo = new Grupo();
        grupo.setNombre(dto.nombre());
        grupo.setDescripcion(dto.descripcion());
        grupo.setImporteObjetivo(dto.importeObjetivo());
        grupo.setFechaLimite(dto.fechaLimite());
        grupo.setPersonasPrevistas(dto.personasPrevistas());
        grupo.setCreador(creador);
        grupo.setCodigoInvitacion(generarCodigoUnico());

        // Guardamos el grupo en la BD para asignarle un id y unimos ya el primer miembro (el creador)
        grupo = grupoRepository.save(grupo);
        miembroGrupoRepository.saveAndFlush(new MiembroGrupo(grupo, creador));
        // Recién creado aún no tiene regalo: su objetivo es el importe, si se puso
        return GrupoDTO.from(grupo, BigDecimal.ZERO, null);
    }

    // Función con la lógica para unirse a un grupo
    @Transactional(rollbackFor = Exception.class)
    public MiembroDTO join(String codigoInvitacion, Long usuarioId)
            throws CodigoInvitacionNoValidoException, GrupoNoAbiertoException, YaEsMiembroException,
                    UsuarioNoEncontradoException {
        Grupo grupo = grupoRepository
                .findByCodigoInvitacion(codigoInvitacion)
                .orElseThrow(() -> new CodigoInvitacionNoValidoException(codigoInvitacion));

        if (grupo.getEstado() != EstadoGrupo.ABIERTO) {
            throw new GrupoNoAbiertoException(grupo.getId());
        }

        MiembroGrupoId miembroGrupoId = new MiembroGrupoId(grupo.getId(), usuarioId);
        if (miembroGrupoRepository.existsById(miembroGrupoId)) {
            throw new YaEsMiembroException(grupo.getId(), usuarioId);
        }

        Usuario usuario = buscarUsuario(usuarioId);
        MiembroGrupo miembroGrupo = new MiembroGrupo(grupo, usuario);
        miembroGrupo = miembroGrupoRepository.saveAndFlush(miembroGrupo);
        return MiembroDTO.from(miembroGrupo);
    }

    // Función para recuperar los miembros ed un grupo, a partir del id de este
    @Transactional(readOnly = true)
    public List<MiembroDTO> getMiembros(Long grupoId, Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException {
        // Comprobamos que el grupo exista
        if (!grupoRepository.existsById(grupoId)) {
            throw new GrupoNoEncontradoException(grupoId);
        }

        // Ahora comprobamos que el usuario sea miembro del grupo
        comprobarMiembro(grupoId, usuarioActual);

        return miembroGrupoRepository.findByGrupoId(grupoId).stream()
                .map(MiembroDTO::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public MiembroDTO getMiembro(Long grupoId, Long usuarioId, Long usuarioActual)
            throws GrupoNoEncontradoException, MiembroNoEncontradoException, SinPermisoException {
        // Comprobamos que exista el grupo
        if (!grupoRepository.existsById(grupoId)) {
            throw new GrupoNoEncontradoException(grupoId);
        }

        // Comprobamos que sea miembro
        comprobarMiembro(grupoId, usuarioActual);

        return miembroGrupoRepository
                .findById(new MiembroGrupoId(grupoId, usuarioId))
                .map(MiembroDTO::from)
                .orElseThrow(() -> new MiembroNoEncontradoException(grupoId, usuarioId));
    }

    // Función que nos permite obtener los grupos de un usuario
    @Transactional(readOnly = true)
    public Page<GrupoDTO> getGruposDeUsuario(Long usuarioId, Long usuarioActual, Pageable pageable)
            throws SinPermisoException, UsuarioNoEncontradoException {
        if (!usuarioRepository.existsById(usuarioId)) {
            throw new UsuarioNoEncontradoException(usuarioId);
        }
        if (!usuarioId.equals(usuarioActual)) {
            throw new SinPermisoException("Solo puedes ver tus grupos!");
        }

        // Una sola consulta con los totales de todos los grupos de la página, en vez de una por grupo (N+1)
        Page<Grupo> grupos = grupoRepository.findGruposDeMiembro(usuarioId, pageable);
        if (grupos.isEmpty()) {
            return grupos.map(grupo -> GrupoDTO.from(grupo, BigDecimal.ZERO, null));
        }

        Map<Long, BigDecimal> totales =
                aportacionRepository
                        .sumarConfirmadasPorGrupo(grupos.map(Grupo::getId).getContent())
                        .stream()
                        .collect(Collectors.toMap(TotalRecaudado::grupoId, TotalRecaudado::total));
        // Igual con el precio de los regalos, para el objetivo de los grupos que no tienen importe
        Map<Long, BigDecimal> precios = regaloRepository
                .preciosPorGrupo(grupos.map(Grupo::getId).getContent())
                .stream()
                .collect(Collectors.toMap(PrecioRegalo::grupoId, PrecioRegalo::precio));
        // Los grupos sin aportaciones confirmadas no salen en la consulta: su total es 0
        return grupos.map(grupo ->
                GrupoDTO.from(grupo, totales.getOrDefault(grupo.getId(), BigDecimal.ZERO), precios.get(grupo.getId())));
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteMiembro(Long grupoId, Long usuarioId, Long usuarioActualId)
            throws GrupoNoEncontradoException, SinPermisoException, MiembroNoEncontradoException,
                    CreadorNoPuedeSalirException, MiembroConAportacionesException {
        // Buscamos primero que el grupo exista
        Grupo grupo = grupoRepository.findById(grupoId).orElseThrow(() -> new GrupoNoEncontradoException(grupoId));

        // Comprobamos que el usuario que quiere hacer el delete sea miembro del grupo
        comprobarMiembro(grupoId, usuarioActualId);

        // Comprobamos ahora que el usuario a eliminar sea del grupo
        MiembroGrupoId miembroGrupoId = new MiembroGrupoId(grupoId, usuarioId);
        if (!miembroGrupoRepository.existsById(miembroGrupoId)) {
            throw new MiembroNoEncontradoException(grupoId, usuarioId);
        }

        // Si el usuario actual (que ejecuta) no es el objetivo a eliminar o no es creador, no puede
        Long creadorId = grupo.getCreador().getId();
        if (!usuarioId.equals(usuarioActualId) && !usuarioActualId.equals(creadorId)) {
            throw new SinPermisoException("Solo el miembro mismo o el creador pueden eliminar participantes.");
        }

        // Si se intenta quitar al creador
        if (usuarioId.equals(creadorId)) {
            throw new CreadorNoPuedeSalirException(grupoId);
        }

        // Si ha hecho aportaciones no puede salir: su dinero forma parte del bote
        if (aportacionRepository.existsByGrupoIdAndUsuarioId(grupoId, usuarioId)) {
            throw new MiembroConAportacionesException(grupoId, usuarioId);
        }

        alertaPrecioRepository.deleteByUsuarioIdAndRegaloGrupoId(usuarioId, grupoId);
        miembroGrupoRepository.deleteById(miembroGrupoId);
    }

    // Función que nos permite asignarle o quitarle la cuota a un miembro
    @Transactional(rollbackFor = Exception.class)
    public MiembroDTO patchMiembro(Long grupoId, Long usuarioId, List<OperacionPatch> operaciones, Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, MiembroNoEncontradoException,
                    PatchInvalidoException {
        // Comprobamos que el grupo exista
        Grupo grupo = grupoRepository.findById(grupoId).orElseThrow(() -> new GrupoNoEncontradoException(grupoId));

        // Comprobamos que quien la ejecuta sea miembro
        comprobarMiembro(grupoId, usuarioActual);

        // Comprobamos que a quien se le asigna esté en el grupo
        MiembroGrupo miembroGrupo = miembroGrupoRepository
                .findById(new MiembroGrupoId(grupoId, usuarioId))
                .orElseThrow(() -> new MiembroNoEncontradoException(grupoId, usuarioId));

        // Comprobamos qu sea el creador quien ejecuta
        if (!usuarioActual.equals(grupo.getCreador().getId())) {
            throw new SinPermisoException("Solo el creador del grupo puede modificar las cuotas.");
        }

        // Comprobamos ahora que el patch vaya a un campo de la whitelist
        for (OperacionPatch op : operaciones) {
            if (op.path() == null) {
                throw new PatchInvalidoException("Falta la ruta (path).");
            }
            if (!CAMPOS_MODIFICABLES_MIEMBRO.contains(op.path())) {
                throw new PatchInvalidoException(
                        "No se puede modificar " + op.path() + ". Es modificable /cuotaAsignada.");
            }
        }

        // Debemos ahora convertir el DTO a JSON para aplicar el cambio y, tras hacerlo, volver al DTO
        ObjectNode documento = jsonMapper.valueToTree(MiembroDTO.from(miembroGrupo));
        MiembroDTO resultado;
        try {
            resultado = jsonMapper.treeToValue(JsonPatch.aplicar(operaciones, documento), MiembroDTO.class);
        } catch (JacksonException e) {
            throw new PatchInvalidoException(
                    "El resultado del patch no es un miembro válido: " + e.getOriginalMessage());
        }

        // Validamos la cuota
        validarCuota(resultado);

        // Le asignamos la cuota al miembro
        miembroGrupo.setCuotaAsignada(resultado.cuotaAsignada());

        // miembroGrupo ya está gestionado por hibernate (lo cargamos con findById en esta transacción), así que el
        // cambio se guardaría igual al hacer commit; el save solo lo hace explícito. Usamos lo que devuelve save
        // por costumbre: cuando save hace un merge (id asignado, como en join) devuelve una copia gestionada
        // y el objeto que le pasamos no se actualiza.
        return MiembroDTO.from(miembroGrupoRepository.save(miembroGrupo));
    }

    // Patch de un grupo. Se pueden modificar: nombre, descripcion, importeObjetivo, fechaLimite, estado,
    // personasPrevistas
    @Transactional(rollbackFor = Exception.class)
    public GrupoDTO patchGrupo(Long grupoId, List<OperacionPatch> operaciones, Long usuarioActual)
            throws GrupoNoEncontradoException, PatchInvalidoException, SinPermisoException,
                    TransicionEstadoNoValidaException, AportacionesSinResolverException {
        // Recuperamos el grupo
        Grupo grupo = grupoRepository.findById(grupoId).orElseThrow(() -> new GrupoNoEncontradoException(grupoId));

        // Comprobamos que quien ejecuta la modificación es miembro y creador del grupo
        comprobarMiembro(grupoId, usuarioActual);
        if (!grupo.getCreador().getId().equals(usuarioActual)) {
            throw new SinPermisoException("Solo el creador del grupo puede modificarlo.");
        }

        // Comprobamos ahora que el patch vaya a un campo de la whitelist
        for (OperacionPatch op : operaciones) {
            if (op.path() == null) {
                throw new PatchInvalidoException("Falta la ruta (path).");
            }
            if (!CAMPOS_MODIFICABLES_GRUPO.contains(op.path())) {
                throw new PatchInvalidoException("No se puede modificar " + op.path()
                        + ". Son modificables /nombre, /descripcion, /importeObjetivo, /fechaLimite, /estado,"
                        + " /personasPrevistas.");
            }
        }

        // El total no se modifica con el patch, pero va en el documento y en la respuesta
        BigDecimal totalRecaudado = aportacionRepository.sumarConfirmadas(grupoId);
        ObjectNode documento = jsonMapper.valueToTree(GrupoDTO.from(grupo, totalRecaudado, null));
        GrupoDTO resultado;
        EstadoGrupo nuevoEstado;
        try {
            ObjectNode parcheado = JsonPatch.aplicar(operaciones, documento);
            resultado = jsonMapper.treeToValue(parcheado, GrupoDTO.class);
            // El estado del grupo es un atributo que está en READ_ONLY, por lo que no va en el POST
            // Esto causa que se tenga que modificar específicamente, ya que treeToValue lo ignora
            JsonNode nodoEstado = parcheado.get("estado");
            if (nodoEstado == null || nodoEstado.isNull()) {
                throw new PatchInvalidoException("El estado del grupo no puede ser nulo.");
            }
            nuevoEstado = jsonMapper.treeToValue(nodoEstado, EstadoGrupo.class);
        } catch (JacksonException e) {
            throw new PatchInvalidoException("El resultado del patch no es un grupo válido: " + e.getOriginalMessage());
        }

        // Validamos el grupo resultante antes de guardarlo
        validarGrupo(resultado, operaciones);

        if (grupo.getEstado() != nuevoEstado && !grupo.getEstado().puedePasarA(nuevoEstado)) {
            throw new TransicionEstadoNoValidaException(grupo.getId(), grupo.getEstado(), nuevoEstado);
        }

        // COMPLETADO es final: si quedaran aportaciones pendientes o marcadas como pagadas, ya no se podrían resolver
        if (grupo.getEstado() != nuevoEstado
                && nuevoEstado == EstadoGrupo.COMPLETADO
                && aportacionRepository.existsByGrupoIdAndEstadoIn(grupoId, EstadoAportacion.SIN_RESOLVER)) {
            throw new AportacionesSinResolverException(grupoId);
        }

        // Guardamos los cambios
        grupo.setNombre(resultado.nombre());
        grupo.setDescripcion(resultado.descripcion());
        grupo.setImporteObjetivo(resultado.importeObjetivo());
        grupo.setFechaLimite(resultado.fechaLimite());
        grupo.setPersonasPrevistas(resultado.personasPrevistas());
        grupo.setEstado(nuevoEstado);

        Grupo guardado = grupoRepository.save(grupo);
        return GrupoDTO.from(guardado, totalRecaudado, precioRegalo(guardado));
    }
}
