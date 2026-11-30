package com.chipin.regalo;

import com.chipin.auth.SinPermisoException;
import com.chipin.grupo.Grupo;
import com.chipin.grupo.GrupoNoEncontradoException;
import com.chipin.grupo.GrupoRepository;
import com.chipin.grupo.MiembroGrupoRepository;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;

@Service
@NullMarked
public class RegaloService {
    private static final String MONEDA_POR_DEFECTO = "EUR";

    private final RegaloRepository regaloRepository;
    private final GrupoRepository grupoRepository;
    private final MiembroGrupoRepository miembroGrupoRepository;

    public record ResultadoGuardar(RegaloDTO regalo, boolean creado) {}

    @Autowired
    public RegaloService(
            RegaloRepository regaloRepository,
            GrupoRepository grupoRepository,
            MiembroGrupoRepository miembroGrupoRepository) {
        this.regaloRepository = regaloRepository;
        this.grupoRepository = grupoRepository;
        this.miembroGrupoRepository = miembroGrupoRepository;
    }

    public RegaloDTO get(Long grupoId, Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, RegaloNoEncontradoException {
        buscarGrupo(grupoId);
        if (!miembroGrupoRepository.existsByGrupoIdAndUsuarioId(grupoId, usuarioActual)) {
            throw new SinPermisoException("Solo los miembros del grupo pueden ver su regalo");
        }
        return regaloRepository
                .findByGrupoId(grupoId)
                .map(RegaloDTO::from)
                .orElseThrow(() -> new RegaloNoEncontradoException(grupoId));
    }

    @Transactional
    public ResultadoGuardar guardar(Long grupoId, RegaloDTO dto, Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException {
        Grupo grupo = buscarGrupo(grupoId);
        comprobarCreador(grupo, usuarioActual);
        Regalo regalo = regaloRepository.findByGrupoId(grupoId).orElse(null);
        boolean creado = regalo == null;
        if (creado) {
            regalo = new Regalo();
            regalo.setGrupo(grupo);
        }

        if (precioCambia(regalo.getPrecioActual(), dto.precioActual())) {
            regalo.setFechaUltimaActualizacion(dto.precioActual() == null ? null : Instant.now());
        }

        regalo.setUrl(dto.url());
        regalo.setNombre(dto.nombre());
        regalo.setImagenUrl(dto.imagenUrl());
        regalo.setTienda(dto.tienda());
        regalo.setPrecioActual(dto.precioActual());
        regalo.setMoneda(dto.moneda() == null ? MONEDA_POR_DEFECTO : dto.moneda());

        return new ResultadoGuardar(RegaloDTO.from(regaloRepository.save(regalo)), creado);
    }

    @Transactional
    public void delete(Long grupoId, Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, RegaloNoEncontradoException {
        Grupo grupo = buscarGrupo(grupoId);
        comprobarCreador(grupo, usuarioActual);
        Regalo regalo =
                regaloRepository.findByGrupoId(grupoId).orElseThrow(() -> new RegaloNoEncontradoException(grupoId));
        regaloRepository.delete(regalo);
    }

    private Grupo buscarGrupo(Long grupoId) throws GrupoNoEncontradoException {
        return grupoRepository.findById(grupoId).orElseThrow(() -> new GrupoNoEncontradoException(grupoId));
    }

    private void comprobarCreador(Grupo grupo, Long usuarioActual) throws SinPermisoException {
        if (!grupo.getCreador().getId().equals(usuarioActual)) {
            throw new SinPermisoException("Solo el creador del grupo puede modificar su regalo");
        }
    }

    private static boolean precioCambia(@Nullable BigDecimal anterior, @Nullable BigDecimal nuevo) {
        if (anterior == null || nuevo == null) {
            return anterior != nuevo;
        }
        return anterior.compareTo(nuevo) != 0;
    }
}
