package com.chipin.regalo;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import org.hibernate.validator.constraints.URL;

import java.math.BigDecimal;
import java.time.Instant;

public record RegaloDTO(
        @Schema(description = "Identificador del regalo", example = "1")
        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        Long id,

        @Schema(description = "Grupo al que pertenece", example = "1")
        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        Long grupoId,

        @Schema(description = "Enlace al producto", example = "https://www.amazon.es/dp/B0EXAMPLE")
        @NotBlank
        @URL
        @Size(max = 1000)
        String url,

        @Schema(description = "Nombre del producto", example = "Auriculares inalámbricos") @Size(max = 255)
        String nombre,

        @Schema(description = "Imagen del producto", example = "https://example.com/auriculares.jpg")
        @URL
        @Size(max = 1000)
        String imagenUrl,

        @Schema(description = "Tienda donde se vende", example = "Amazon") @Size(max = 100)
        String tienda,

        @Schema(description = "Último precio conocido", example = "79.99") @Positive @Digits(integer = 8, fraction = 2)
        BigDecimal precioActual,

        @Schema(description = "Código de moneda ISO 4217; `EUR` si no se indica", example = "EUR")
        @Pattern(regexp = "[A-Z]{3}")
        String moneda,

        @Schema(description = "Último cambio de precio") @JsonProperty(access = JsonProperty.Access.READ_ONLY)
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
