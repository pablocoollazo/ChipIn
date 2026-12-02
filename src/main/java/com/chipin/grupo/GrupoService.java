package com.chipin.grupo;

import com.chipin.auth.SinPermisoException;
import com.chipin.usuario.Usuario;
import com.chipin.usuario.UsuarioNoEncontradoException;
import com.chipin.usuario.UsuarioRepository;
import org.jspecify.annotations.NullMarked;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.List;

@Service
@NullMarked
public class GrupoService {
    // Vamos a especificar el alfabeto para eliminar I/1 y 0/O
    private static final String ALFABETO_CODIGO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int LONGITUD_CODIGO = 8;
    // SecureRandom para generar el código único de forma segura
    private static final SecureRandom RANDOM = new SecureRandom();

    private final GrupoRepository grupoRepository;
    private final MiembroGrupoRepository miembroGrupoRepository;
    private final UsuarioRepository usuarioRepository;

    // Constructor del servicio
    @Autowired
    public GrupoService(GrupoRepository grupoRepository,
                        MiembroGrupoRepository miembroGrupoRepository,
                        UsuarioRepository usuarioRepository) {
        this.grupoRepository = grupoRepository;
        this.miembroGrupoRepository = miembroGrupoRepository;
        this.usuarioRepository = usuarioRepository;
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
        if(!miembroGrupoRepository.existsById(new MiembroGrupoId(grupoId, usuarioActual))) {
            throw new SinPermisoException("No eres miembro de este grupo");
        }
    }

    // Get de un DTO del grupo a partir del id del mismo
    @Transactional(readOnly = true)
    public GrupoDTO get(Long grupoId, Long usuarioActual) throws GrupoNoEncontradoException, SinPermisoException {
        // Comprobamos que el grupo exista
        Grupo grupo = grupoRepository.findById(grupoId)
                .orElseThrow(() -> new GrupoNoEncontradoException(grupoId));

        // Comprobamos que sea miembro del grupo para que pueda verlo
        comprobarMiembro(grupoId, usuarioActual);

        // El objeto grupo devuelto por findById se introduce como argmento en el from de GrupoDTO
        return GrupoDTO.from(grupo);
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
        grupo.setCreador(creador);
        grupo.setCodigoInvitacion(generarCodigoUnico());

        // Guardamos el grupo en la BD para asignarle un id y unimos ya el primer miembro (el creador)
        grupo = grupoRepository.save(grupo);
        miembroGrupoRepository.saveAndFlush(new MiembroGrupo(grupo, creador));
        return GrupoDTO.from(grupo);
    }

    // Función con la lógica para unirse a un grupo
    @Transactional(rollbackFor = Exception.class)
    public MiembroDTO join(String codigoInvitacion, Long usuarioId)
            throws CodigoInvitacionNoValidoException, GrupoNoAbiertoException,
            YaEsMiembroException, UsuarioNoEncontradoException {
        Grupo grupo = grupoRepository.findByCodigoInvitacion(codigoInvitacion)
                .orElseThrow(() -> new CodigoInvitacionNoValidoException(codigoInvitacion));

        if(grupo.getEstado() != EstadoGrupo.ABIERTO) {
            throw new GrupoNoAbiertoException(grupo.getId());
        }

        MiembroGrupoId miembroGrupoId = new MiembroGrupoId(grupo.getId(), usuarioId);
        if(miembroGrupoRepository.existsById(miembroGrupoId)) {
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
        if(!grupoRepository.existsById(grupoId)) {
            throw new GrupoNoEncontradoException(grupoId);
        }

        // Ahora comprobamos que el usuario sea miembro del grupo
        comprobarMiembro(grupoId, usuarioActual);

        return miembroGrupoRepository.findByGrupoId(grupoId).stream().map(MiembroDTO::from).toList();
    }

    @Transactional(readOnly = true)
    public MiembroDTO getMiembro(Long grupoId, Long usuarioId, Long usuarioActual)
            throws GrupoNoEncontradoException, MiembroNoEncontradoException, SinPermisoException {
        // Comprobamos que exista el grupo
        if(!grupoRepository.existsById(grupoId)) {
            throw new GrupoNoEncontradoException(grupoId);
        }

        // Comprobamos que sea miembro
        comprobarMiembro(grupoId, usuarioActual);

        return miembroGrupoRepository.findById(new MiembroGrupoId(grupoId, usuarioId)).map(MiembroDTO::from)
                .orElseThrow(() -> new MiembroNoEncontradoException(grupoId, usuarioId));
    }

    // Función que nos permite obtener los grupos de un usuario
    @Transactional(readOnly = true)
    public Page<GrupoDTO> getGruposDeUsuario(Long usuarioId, Long usuarioActual, Pageable pageable)
        throws SinPermisoException, UsuarioNoEncontradoException {
        if(!usuarioRepository.existsById(usuarioId)) {
            throw new UsuarioNoEncontradoException(usuarioId);
        }
        if(!usuarioId.equals(usuarioActual)) {
            throw new SinPermisoException("Solo puedes ver tus grupos!");
        }

        return grupoRepository.findGruposDeMiembro(usuarioId, pageable).map(GrupoDTO::from);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteMiembro(Long grupoId, Long usuarioId, Long usuarioActualId)
            throws GrupoNoEncontradoException, SinPermisoException, MiembroNoEncontradoException,
            CreadorNoPuedeSalirException {
        // Buscamos primero que el grupo exista
        Grupo grupo = grupoRepository.findById(grupoId).orElseThrow(() -> new GrupoNoEncontradoException(grupoId));

        // Comprobamos que el usuario que quiere hacer el delete sea miembro del grupo
        comprobarMiembro(grupoId, usuarioActualId);

        // Comprobamos ahora que el usuario a eliminar sea del grupo
        MiembroGrupoId miembroGrupoId = new MiembroGrupoId(grupoId, usuarioId);
        if(!miembroGrupoRepository.existsById(miembroGrupoId)) {
            throw new MiembroNoEncontradoException(grupoId, usuarioId);
        }

        // Si el usuario actual (que ejecuta) no es el objetivo a eliminar o no es creador, no puede
        Long creadorId = grupo.getCreador().getId();
        if(!usuarioId.equals(usuarioActualId) && !usuarioActualId.equals(creadorId)) {
            throw new SinPermisoException("Solo el miembro mismo o el creador pueden eliminar participantes.");
        }

        // Si se intenta quitar al creador
        if (usuarioId.equals(creadorId)) {
            throw new CreadorNoPuedeSalirException(grupoId);
        }

        //TODO cnd teña aportacións

        miembroGrupoRepository.deleteById(miembroGrupoId);
    }
}
