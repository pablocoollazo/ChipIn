package com.chipin.aportacion;

import com.chipin.auth.SinPermisoException;
import com.chipin.pago.PagoNoDisponibleException;
import com.chipin.pago.PasarelaPago;
import com.chipin.pago.SesionPago;
import com.chipin.grupo.EstadoGrupo;
import com.chipin.grupo.Grupo;
import com.chipin.grupo.GrupoNoAbiertoException;
import com.chipin.grupo.GrupoNoEncontradoException;
import com.chipin.grupo.GrupoService;
import com.chipin.patch.JsonPatch;
import com.chipin.patch.OperacionPatch;
import com.chipin.patch.PatchInvalidoException;
import com.chipin.usuario.Usuario;
import com.chipin.usuario.UsuarioNoEncontradoException;
import com.chipin.usuario.UsuarioRepository;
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

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
@NullMarked
public class AportacionService {
    private static final Set<String> CAMPOS_MODIFICABLES = Set.of("/estado");

    // Al crear se devuelve la aportación si se ha creado ahora con 201 o con 200 si ya existía
    // El boolean "creada" es a modo de "Es creada ahora mismo?"
    // Además, devovlemos un record ya que se necesita saber la aportación Y si devolver 200 o 201
    public record ResultadoCrear(AportacionDTO aportacionDTO, boolean creada) {}

    private final AportacionRepository aportacionRepository;
    private final GrupoService grupoService;
    private final UsuarioRepository usuarioRepository;
    private final JsonMapper jsonMapper;
    private final PasarelaPago pasarelaPago;

    @Autowired
    public AportacionService(AportacionRepository aportacionRepository,
                             GrupoService grupoService,
                             UsuarioRepository usuarioRepository,
                             JsonMapper jsonMapper,
                             PasarelaPago pasarelaPago) {
        this.aportacionRepository = aportacionRepository;
        this.grupoService = grupoService;
        this.usuarioRepository = usuarioRepository;
        this.jsonMapper = jsonMapper;
        this.pasarelaPago = pasarelaPago;
    }

    // Crear una aportación. Si es con tarjeta (AUTOMATICO), se crea también su página de pago en Stripe
    @Transactional(rollbackFor = Exception.class)
    public ResultadoCrear create(Long grupoId, AportacionDTO dto, String claveIdempotencia, Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, ClaveIdempotenciaEnUsoException,
            GrupoNoAbiertoException, UsuarioNoEncontradoException, PagoNoDisponibleException {
        // 404 si el grupo no existe, 403 si no es miembro qn hace la petición
        Grupo grupo = grupoService.buscarComoMiembro(grupoId, usuarioActual);

        // Buscamos si existe una aportación con la misma clave de idempotencia para que no se duplique
        Optional<Aportacion> existente = aportacionRepository.findByClaveIdempotencia(claveIdempotencia);
        if(existente.isPresent()) {
            // Si existe, comprobamos que coincidan tanto el grupo como el usuario. Si no es el caso, ya está en uso
            Aportacion aportacion = existente.get();
            if(!aportacion.getGrupo().getId().equals(grupoId)
                    || !aportacion.getUsuario().getId().equals(usuarioActual)) {
                throw new ClaveIdempotenciaEnUsoException(claveIdempotencia);
            }
            // Si coinciden, se devuelve la existente (es creada ahora? -> false)
            return new ResultadoCrear(AportacionDTO.from(aportacion, urlPagoPendiente(aportacion)), false);
        }

        // Como se tiene que crear la aportación, se comprueba que el grupo acepte aportaciones
        if(grupo.getEstado() != EstadoGrupo.ABIERTO) {
            throw new GrupoNoAbiertoException(grupoId);
        }

        // Creamos el objeto de aportación y devolvemos el record de la aportación
        Aportacion aportacion = new Aportacion();
        aportacion.setGrupo(grupo);
        Usuario usuario = usuarioRepository.findById(usuarioActual)
                .orElseThrow(() -> new UsuarioNoEncontradoException(usuarioActual));
        aportacion.setUsuario(usuario);
        aportacion.setImporte(dto.importe());
        aportacion.setMetodo(dto.metodo());
        aportacion.setComentario(dto.comentario());
        aportacion.setClaveIdempotencia(claveIdempotencia);
        Aportacion guardada = aportacionRepository.save(aportacion);

        // La página de pago se crea después de guardarla porque Stripe necesita su id. Si Stripe falla, el
        // rollback la borra y se puede reintentar con la misma clave
        String urlPago = null;
        if(guardada.getMetodo() == MetodoPago.AUTOMATICO) {
            SesionPago sesion = pasarelaPago.crearSesion(guardada);
            guardada.setReferenciaExterna(sesion.id());
            urlPago = sesion.url();
        }
        return new ResultadoCrear(AportacionDTO.from(guardada, urlPago), true);
    }

    // Si se reintenta crear un pago con tarjeta que aún no se ha pagado, se devuelve otra vez su página de pago
    private @Nullable String urlPagoPendiente(Aportacion aportacion) throws PagoNoDisponibleException {
        if(aportacion.getMetodo() != MetodoPago.AUTOMATICO || aportacion.getEstado() != EstadoAportacion.PENDIENTE
                || aportacion.getReferenciaExterna() == null) {
            return null;
        }
        return pasarelaPago.urlSesion(aportacion.getReferenciaExterna());
    }

    // Aportaciones de un grupo, paginadas. Las pueden ver todos sus miembros
    @Transactional(readOnly = true)
    public Page<AportacionDTO> getAportaciones(Long grupoId, Long usuarioActual, Pageable pageable)
            throws GrupoNoEncontradoException, SinPermisoException {
        // Comprobamos que el usuario que hace la petición sea miembro del grupo
        grupoService.buscarComoMiembro(grupoId, usuarioActual);

        // Devolvemos las aportaciones paginadas y mapeadas a su DTO
        return aportacionRepository.findByGrupoId(grupoId, pageable).map(AportacionDTO::from);
    }

    // Una aportación concreta del grupo
    @Transactional(readOnly = true)
    public AportacionDTO get(Long grupoId, Long aportacionId, Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, AportacionNoEncontradaException {
        // Comprobamos que el solicitante sea miembro y devolvemos el DTO de la aportacion solicitada
        grupoService.buscarComoMiembro(grupoId, usuarioActual);
        return aportacionRepository.findByIdAndGrupoId(aportacionId, grupoId).map(AportacionDTO::from)
                .orElseThrow(() -> new AportacionNoEncontradaException(grupoId, aportacionId));
    }

    // Cambiar el estado con JSON Patch. El que paga la marca como pagada; el creador la confirma o la rechaza
    @Transactional(rollbackFor = Exception.class)
    public AportacionDTO patch(Long grupoId, Long aportacionId, List<OperacionPatch> operaciones, Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, AportacionNoEncontradaException,
            PatchInvalidoException, GrupoCompletadoException, TransicionAportacionNoValidaException,
            AportacionConTarjetaException {
        // Comprobamos que sea miembro del grupo y buscamos la aportación concreta en el grupo
        Grupo grupo = grupoService.buscarComoMiembro(grupoId, usuarioActual);
        Aportacion aportacion = aportacionRepository.findByIdAndGrupoId(aportacionId, grupoId)
                .orElseThrow(() -> new AportacionNoEncontradaException(grupoId, aportacionId));

        // 400 si el patch toca algo que no sea el estado
        for(OperacionPatch op : operaciones) {
            if(op.path() == null) {
                throw new PatchInvalidoException("Falta la ruta (path).");
            }
            if(!CAMPOS_MODIFICABLES.contains(op.path())) {
                throw new PatchInvalidoException("No se puede modificar " + op.path() + ". Solo es modificable /estado.");
            }
        }

        // Es READ_ONLY en el DTO, así que se lee directamente del JSON parcheado, como en el grupo
        // Aplicamos las operaciones sobre el JSON de la aportación y recuperamos su nuevo estado
        ObjectNode parcheado = JsonPatch.aplicar(operaciones, jsonMapper.valueToTree(AportacionDTO.from(aportacion)));
        JsonNode nodoEstado = parcheado.get("estado");
        if(nodoEstado == null || nodoEstado.isNull()) {
            throw new PatchInvalidoException("El estado de la aportación no puede ser nulo.");
        }
        // Guardamos el nuevo estado en una variable, ya que si hiciésemos el treeToValue al DTO, lo ignoraría
        EstadoAportacion nuevoEstado;
        try {
            nuevoEstado = jsonMapper.treeToValue(nodoEstado, EstadoAportacion.class);
        } catch(JacksonException e) {
            throw new PatchInvalidoException("Estado no válido: " + e.getOriginalMessage());
        }

        // SI no cambió el estado ya devolvemos la aportación
        EstadoAportacion estadoActual = aportacion.getEstado();
        if(nuevoEstado == estadoActual) {
            return AportacionDTO.from(aportacion);
        }

        // Las de tarjeta no se marcan ni se confirman a mano: su estado solo lo cambia el webhook de Stripe
        if(aportacion.getMetodo() == MetodoPago.AUTOMATICO) {
            throw new AportacionConTarjetaException(aportacionId);
        }

        // Comprobamos que si se marca como pagada, solo fuese quien la aporta
        if(nuevoEstado == EstadoAportacion.MARCADA_PAGADA) {
            if(!usuarioActual.equals(aportacion.getUsuario().getId())) {
                throw new SinPermisoException("Solo quien hace la aportación puede marcarla como pagada.");
            }
        }
        // En caso de que se cambie a otro estado (de momento confirmada/rechazada), se verifica que sea el creador
        else if(!usuarioActual.equals(grupo.getCreador().getId())) {
            throw new SinPermisoException("Solo el creador del grupo puede confirmar o rechazar aportaciones.");
        }

        // Comprobamos el estado del grupo y que la transición sea válida
        if(grupo.getEstado() == EstadoGrupo.COMPLETADO) {
            throw new GrupoCompletadoException(grupoId);
        }
        if(!estadoActual.puedePasarA(nuevoEstado)) {
            throw new TransicionAportacionNoValidaException(aportacionId, estadoActual, nuevoEstado);
        }

        // En función de la transición, actualizamos la fecha y se devuelve
        aportacion.setEstado(nuevoEstado);
        if(nuevoEstado == EstadoAportacion.MARCADA_PAGADA) {
            aportacion.setFechaMarcadoPagado(Instant.now());
        }
        else if(nuevoEstado == EstadoAportacion.CONFIRMADA) {
            aportacion.setFechaConfirmacion(Instant.now());
        }
        return AportacionDTO.from(aportacionRepository.save(aportacion));
    }
}
