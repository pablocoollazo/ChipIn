package com.chipin.regalo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;

public record HistorialPrecioDTO(
        @Schema(description = "Identificador del registro", example = "1")
        Long id,

        @Schema(description = "Precio registrado", example = "79.99")
        BigDecimal precio,

        @Schema(description = "Momento del cambio de precio")
        Instant fecha) {
    public static HistorialPrecioDTO from(HistorialPrecio historialPrecio) {
        return new HistorialPrecioDTO(historialPrecio.getId(), historialPrecio.getPrecio(), historialPrecio.getFecha());
    }
}
