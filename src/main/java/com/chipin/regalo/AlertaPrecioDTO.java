package com.chipin.regalo;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.time.Instant;

public record AlertaPrecioDTO(
        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        Long id,

        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        Long regaloId,

        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        Long usuarioId,

        @NotNull @Positive @Digits(integer = 8, fraction = 2)
        BigDecimal precioUmbral,

        @Nullable Boolean activa,

        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        Instant fechaCreacion,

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
