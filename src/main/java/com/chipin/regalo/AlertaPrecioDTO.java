package com.chipin.regalo;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.time.Instant;

public record AlertaPrecioDTO(
        @Schema(description = "Identificador de la alerta", example = "1")
        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        Long id,

        @Schema(description = "Regalo vigilado", example = "1") @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        Long regaloId,

        @Schema(description = "Dueño de la alerta (sale del token)", example = "1")
        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        Long usuarioId,

        @Schema(description = "Avisar cuando el precio baje de este importe", example = "65.00")
        @NotNull
        @Positive
        @Digits(integer = 8, fraction = 2)
        BigDecimal precioUmbral,

        @Schema(description = "Si la alerta está activa; por defecto `true`", example = "true") @Nullable
        Boolean activa,

        @Schema(description = "Fecha de creación") @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        Instant fechaCreacion,

        @Schema(description = "Cuándo se disparó; `null` si todavía no")
        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        Instant fechaDisparo) {
    public static AlertaPrecioDTO from(AlertaPrecio alertaPrecio) {
        return new AlertaPrecioDTO(
                alertaPrecio.getId(),
                alertaPrecio.getRegalo().getId(),
                alertaPrecio.getUsuario().getId(),
                alertaPrecio.getPrecioUmbral(),
                alertaPrecio.isActiva(),
                alertaPrecio.getFechaCreacion(),
                alertaPrecio.getFechaDisparo());
    }
}
