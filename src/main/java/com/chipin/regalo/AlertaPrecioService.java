package com.chipin.regalo;

import com.chipin.auth.SinPermisoException;
import com.chipin.grupo.GrupoNoEncontradoException;
import com.chipin.usuario.UsuarioRepository;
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
public class AlertaPrecioService {
    private final RegaloService regaloService;
    private final UsuarioRepository usuarioRepository;
    private final AlertaPrecioRepository alertaPrecioRepository;

    @Autowired
    public AlertaPrecioService(
            RegaloService regaloService,
            UsuarioRepository usuarioRepository,
            AlertaPrecioRepository alertaPrecioRepository) {
        this.regaloService = regaloService;
        this.usuarioRepository = usuarioRepository;
        this.alertaPrecioRepository = alertaPrecioRepository;
    }

    @Transactional(rollbackFor = Exception.class)
    public AlertaPrecioDTO crear(Long grupoId, AlertaPrecioDTO dto, Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, RegaloNoEncontradoException,
                    AlertaPrecioDuplicadaException {
        Regalo regalo = regaloService.buscarRegaloComoMiembro(grupoId, usuarioActual);
        if (alertaPrecioRepository.existsByRegaloIdAndUsuarioId(regalo.getId(), usuarioActual)) {
            throw new AlertaPrecioDuplicadaException(grupoId);
        }

        AlertaPrecio alerta = new AlertaPrecio();
        alerta.setRegalo(regalo);
        alerta.setUsuario(usuarioRepository.getReferenceById(usuarioActual));
        alerta.setPrecioUmbral(dto.precioUmbral());
        alerta.setActiva(activaOPorDefecto(dto.activa()));
        dispararSiYaSeCumple(alerta, regalo);

        return AlertaPrecioDTO.from(alertaPrecioRepository.save(alerta));
    }

    public List<AlertaPrecioDTO> listar(Long grupoId, Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, RegaloNoEncontradoException {
        Regalo regalo = regaloService.buscarRegaloComoMiembro(grupoId, usuarioActual);
        return alertaPrecioRepository.findByRegaloIdAndUsuarioId(regalo.getId(), usuarioActual).stream()
                .map(AlertaPrecioDTO::from)
                .toList();
    }

    public AlertaPrecioDTO get(Long grupoId, Long alertaId, Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, RegaloNoEncontradoException,
                    AlertaPrecioNoEncontradaException {
        return AlertaPrecioDTO.from(buscarAlertaPropia(grupoId, alertaId, usuarioActual));
    }

    @Transactional(rollbackFor = Exception.class)
    public AlertaPrecioDTO put(Long grupoId, Long alertaId, AlertaPrecioDTO dto, Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, RegaloNoEncontradoException,
                    AlertaPrecioNoEncontradaException {
        AlertaPrecio alerta = buscarAlertaPropia(grupoId, alertaId, usuarioActual);
        alerta.setPrecioUmbral(dto.precioUmbral());
        alerta.setActiva(activaOPorDefecto(dto.activa()));
        alerta.setFechaDisparo(null);
        dispararSiYaSeCumple(alerta, alerta.getRegalo());
        return AlertaPrecioDTO.from(alertaPrecioRepository.save(alerta));
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long grupoId, Long alertaId, Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, RegaloNoEncontradoException,
                    AlertaPrecioNoEncontradaException {
        alertaPrecioRepository.delete(buscarAlertaPropia(grupoId, alertaId, usuarioActual));
    }

    private AlertaPrecio buscarAlertaPropia(Long grupoId, Long alertaId, Long usuarioActual)
            throws GrupoNoEncontradoException, SinPermisoException, RegaloNoEncontradoException,
                    AlertaPrecioNoEncontradaException {
        Regalo regalo = regaloService.buscarRegaloComoMiembro(grupoId, usuarioActual);
        AlertaPrecio alerta = alertaPrecioRepository
                .findByIdAndRegaloId(alertaId, regalo.getId())
                .orElseThrow(() -> new AlertaPrecioNoEncontradaException(alertaId));
        if (!alerta.getUsuario().getId().equals(usuarioActual)) {
            throw new SinPermisoException("Solo puedes ver y modificar tus propias alertas de precio");
        }
        return alerta;
    }

    private static boolean activaOPorDefecto(@Nullable Boolean activa) {
        return activa == null || activa;
    }

    private static void dispararSiYaSeCumple(AlertaPrecio alerta, Regalo regalo) {
        BigDecimal precio = regalo.getPrecioActual();
        if (!alerta.isActiva() || precio == null) {
            return;
        }
        if (alerta.getPrecioUmbral().compareTo(precio) >= 0) {
            alerta.setFechaDisparo(Instant.now());
        }
    }
}
