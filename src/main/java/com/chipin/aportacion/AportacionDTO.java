package com.chipin.aportacion;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;

// El usuario al hacer la aportación solo debe indicar el importe y la forma. Opcionalmente añade un comentario
public record AportacionDTO(@JsonProperty(access = JsonProperty.Access.READ_ONLY) Long id,
                            @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long grupoId,
                            @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long usuarioId,
                            @NotNull @Positive @Digits(integer = 8, fraction = 2) BigDecimal importe,
                            @NotNull MetodoPago metodo,
                            @Size(max = 255) String comentario,
                            @JsonProperty(access = JsonProperty.Access.READ_ONLY) EstadoAportacion estado,
                            @JsonProperty(access = JsonProperty.Access.READ_ONLY) Instant fechaCreacion,
                            @JsonProperty(access = JsonProperty.Access.READ_ONLY) Instant fechaMarcadoPagado,
                            @JsonProperty(access = JsonProperty.Access.READ_ONLY) Instant fechaConfirmacion) {

    // Metodo para convertir un objeto Aportacion a AportacionDTO
    public static AportacionDTO from(Aportacion aportacion) {
        return new AportacionDTO(
                aportacion.getId(),
                aportacion.getGrupo().getId(),
                aportacion.getUsuario().getId(),
                aportacion.getImporte(),
                aportacion.getMetodo(),
                aportacion.getComentario(),
                aportacion.getEstado(),
                aportacion.getFechaCreacion(),
                aportacion.getFechaMarcadoPagado(),
                aportacion.getFechaConfirmacion()
        );
    }
}
