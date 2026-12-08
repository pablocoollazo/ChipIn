package com.chipin.regalo;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NullMarked;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Component
@Slf4j
@NullMarked
public class ActualizadorPrecios {
    private final RegaloService regaloService;
    private final ProveedorPrecios proveedorPrecios;

    public ActualizadorPrecios(RegaloService regaloService, ProveedorPrecios proveedorPrecios) {
        this.regaloService = regaloService;
        this.proveedorPrecios = proveedorPrecios;
    }

    @Scheduled(cron = "${chipin.precios.cron}")
    public void actualizarPrecios() {
        List<Regalo> regalos = regaloService.buscarRegalosParaActualizar();
        log.info("Actualizando el precio de {} regalos", regalos.size());

        for (Regalo regalo : regalos) {
            try {
                Optional<BigDecimal> precio =
                        proveedorPrecios.consultar(regalo).map(FichaProducto::precio);
                if (precio.isPresent()) {
                    regaloService.actualizarPrecio(regalo.getId(), precio.get());
                } else {
                    log.info("Regalo {}: sin precio que consultar, se salta", regalo.getId());
                }
            } catch (RuntimeException e) {
                log.warn("Regalo {}: no se pudo actualizar el precio", regalo.getId(), e);
            }
        }
    }
}
