package com.chipin.regalo;

import com.chipin.auth.SinPermisoException;
import com.chipin.grupo.*;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Service
@NullMarked
@Slf4j
public class RegaloService {
    private static final String MONEDA_POR_DEFECTO = "EUR";

    private final RegaloRepository regaloRepository;
    private final GrupoRepository grupoRepository;
    private final MiembroGrupoRepository miembroGrupoRepository;
    private final HistorialPrecioRepository historialPrecioRepository;
    private final AlertaPrecioRepository alertaPrecioRepository;

    public record ResultadoGuardar(RegaloDTO regalo, boolean creado) {}

    @Autowired
    public RegaloService(
            RegaloRepository regaloRepository,
            GrupoRepository grupoRepository,
            MiembroGrupoRepository miembroGrupoRepository,
            HistorialPrecioRepository historialPrecioRepository,
            AlertaPrecioRepository alertaPrecioRepository) {
        this.regaloRepository = regaloRepository;
        this.grupoRepository = grupoRepository;
        this.miembroGrupoRepository = miembroGrupoRepository;
        this.historialPrecioRepository = historialPrecioRepository;
        this.alertaPrecioRepository = alertaPrecioRepository;
    }

    public RegaloDTO get(Long grupoId, Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, RegaloNoEncontradoException {
        return RegaloDTO.from(buscarRegaloComoMiembro(grupoId, usuarioActual));
    }

    public List<HistorialPrecioDTO> getHistorialPrecios(Long grupoId, Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, RegaloNoEncontradoException {
        Regalo regalo = buscarRegaloComoMiembro(grupoId, usuarioActual);
        return historialPrecioRepository.findByRegaloIdOrderByFechaAsc(regalo.getId()).stream()
                .map(HistorialPrecioDTO::from)
                .toList();
    }

    @Transactional(rollbackFor = Exception.class)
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

        regalo.setUrl(dto.url());
        regalo.setNombre(dto.nombre());
        regalo.setImagenUrl(dto.imagenUrl());
        regalo.setTienda(dto.tienda());
        regalo.setMoneda(dto.moneda() == null ? MONEDA_POR_DEFECTO : dto.moneda());

        Regalo guardado = regaloRepository.save(regalo);

        aplicarPrecio(guardado, dto.precioActual());

        return new ResultadoGuardar(RegaloDTO.from(guardado), creado);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long grupoId, Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, RegaloNoEncontradoException {
        Grupo grupo = buscarGrupo(grupoId);
        comprobarCreador(grupo, usuarioActual);
        Regalo regalo =
                regaloRepository.findByGrupoId(grupoId).orElseThrow(() -> new RegaloNoEncontradoException(grupoId));
        alertaPrecioRepository.deleteByRegaloId(regalo.getId());
        historialPrecioRepository.deleteByRegaloId(regalo.getId());
        regaloRepository.delete(regalo);
    }

    @Transactional(rollbackFor = Exception.class)
    public void actualizarPrecio(Long regaloId, BigDecimal precioNuevo) {
        regaloRepository.findById(regaloId).ifPresent(regalo -> aplicarPrecio(regalo, precioNuevo));
    }

    public List<Regalo> buscarRegalosParaActualizar() {
        return regaloRepository.findByGrupoEstado(EstadoGrupo.ABIERTO);
    }

    private Grupo buscarGrupo(Long grupoId) throws GrupoNoEncontradoException {
        return grupoRepository.findById(grupoId).orElseThrow(() -> new GrupoNoEncontradoException(grupoId));
    }

    private void comprobarCreador(Grupo grupo, Long usuarioActual) throws SinPermisoException {
        if (!grupo.getCreador().getId().equals(usuarioActual)) {
            throw new SinPermisoException("Solo el creador del grupo puede modificar su regalo");
        }
    }

    Regalo buscarRegaloComoMiembro(Long grupoId, Long usuarioId)
            throws GrupoNoEncontradoException, SinPermisoException, RegaloNoEncontradoException {
        buscarGrupo(grupoId);
        if (!miembroGrupoRepository.existsByGrupoIdAndUsuarioId(grupoId, usuarioId)) {
            throw new SinPermisoException("Solo los miembros del grupo pueden ver su regalo");
        }
        return regaloRepository.findByGrupoId(grupoId).orElseThrow(() -> new RegaloNoEncontradoException(grupoId));
    }

    private void registrarPrecio(Regalo regalo, BigDecimal precio, Instant fecha) {
        HistorialPrecio historialPrecio = new HistorialPrecio();
        historialPrecio.setRegalo(regalo);
        historialPrecio.setPrecio(precio);
        historialPrecio.setFecha(fecha);
        historialPrecioRepository.save(historialPrecio);
    }

    private static boolean precioCambia(@Nullable BigDecimal anterior, @Nullable BigDecimal nuevo) {
        if (anterior == null || nuevo == null) {
            return anterior != nuevo;
        }
        return anterior.compareTo(nuevo) != 0;
    }

    private void dispararAlertas(Regalo regalo, BigDecimal precioNuevo, Instant fecha) {
        alertaPrecioRepository
                .findByRegaloIdAndActivaTrueAndFechaDisparoIsNullAndPrecioUmbralGreaterThanEqual(
                        regalo.getId(), precioNuevo)
                .forEach(alerta -> {
                    alerta.setFechaDisparo(fecha);
                    log.info(
                            "Disparando alerta de precio {} para regalo {} con precio nuevo {} para usuario {}",
                            alerta.getId(),
                            regalo.getId(),
                            precioNuevo,
                            alerta.getUsuario().getId());
                });
    }

    private void aplicarPrecio(Regalo regalo, @Nullable BigDecimal precioNuevo) {
        if (precioCambia(regalo.getPrecioActual(), precioNuevo)) {
            Instant ahora = Instant.now();
            regalo.setPrecioActual(precioNuevo);
            regalo.setFechaUltimaActualizacion(precioNuevo == null ? null : ahora);
            if (precioNuevo != null) {
                registrarPrecio(regalo, precioNuevo, ahora);
                dispararAlertas(regalo, precioNuevo, ahora);
            }
        }
    }
}
