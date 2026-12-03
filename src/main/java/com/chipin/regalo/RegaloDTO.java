package com.chipin.regalo;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.*;
import org.hibernate.validator.constraints.URL;

import java.math.BigDecimal;
import java.time.Instant;

public record RegaloDTO(
        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        Long id,

        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        Long grupoId,

        @NotBlank @URL @Size(max = 1000) String url,
        @Size(max = 255) String nombre,
        @URL @Size(max = 1000) String imagenUrl,
        @Size(max = 100) String tienda,
        @Positive @Digits(integer = 8, fraction = 2) BigDecimal precioActual,
        @Pattern(regexp = "[A-Z]{3}") String moneda,

        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        Instant fechaUltimaActualizacion) {

    public static RegaloDTO from(Regalo regalo) {
        return new RegaloDTO(
                regalo.getId(),
                regalo.getGrupo().getId(),
                regalo.getUrl(),
                regalo.getNombre(),
                regalo.getImagenUrl(),
                regalo.getTienda(),
                regalo.getPrecioActual(),
                regalo.getMoneda(),
                regalo.getFechaUltimaActualizacion());
    }
}
