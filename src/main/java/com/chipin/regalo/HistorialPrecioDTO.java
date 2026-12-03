package com.chipin.regalo;

import java.math.BigDecimal;
import java.time.Instant;

public record HistorialPrecioDTO(Long id, BigDecimal precio, Instant fecha) {
    public static HistorialPrecioDTO from(HistorialPrecio historialPrecio) {
        return new HistorialPrecioDTO(historialPrecio.getId(), historialPrecio.getPrecio(), historialPrecio.getFecha());
    }
}
