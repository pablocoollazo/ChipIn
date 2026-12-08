package com.chipin.aportacion;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;

// El usuario al hacer la aportación solo debe indicar el importe y la forma. Opcionalmente añade un comentario
public record AportacionDTO(
        @Schema(description = "Asignado por el servidor. Identificador de la aportación.", example = "1")
        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        Long id,

        @Schema(description = "Asignado por el servidor. Identificador del grupo al que está asociada la aportación.",
                example = "1")
        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        Long grupoId,

        @Schema(description = "Asignado por el servidor. Identificador del usuario que realiza la aportación.",
                example = "1")
        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        Long usuarioId,

        @Schema(description = "Importe aportado, con dos dígitos decimales.", example = "12.34")
        @NotNull @Positive @Digits(integer = 8, fraction = 2)
        BigDecimal importe,

        @Schema(description = "Método de pago: MANUAL (Bizum o efectivo, lo confirma el creador) o " +
                "AUTOMATICO (tarjeta con Stripe, se confirma sola al pagar).", example = "MANUAL")
        @NotNull
        MetodoPago metodo,

        @Schema(description = "Anotación opcional que puede añadir el usuario que hace la aportación.",
                example = "Esta es la primera mitad de lo que debo. Cuando cobre mando la segunda parte.")
        @Size(max = 255)
        String comentario,

        @Schema(description = "Asignado por el servidor. Estado en el que se encuentra la aportación (" +
                "PENDIENTE, MARCADA_PAGADA, CONFIRMADA o RECHAZADA).", example = "MARCADA_PAGADA")
        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        EstadoAportacion estado,

        @Schema(description = "Asignado por el servidor. Fecha en la que se hace la aportación.")
        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        Instant fechaCreacion,

        @Schema(description = "Asignado por el servidor. Fecha en la que el usuario la marca como pagada.")
        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        Instant fechaMarcadoPagado,

        @Schema(description = "Asignado por el servidor. Fecha en la que el creador confirma la aportación. " +
                "Si se rechaza o no se ha confirmado, tiene null.")
        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        Instant fechaConfirmacion,
        @Schema(description = "Asignado por el servidor. Solo al crear una aportación con tarjeta (AUTOMATICO): " +
                "página de Stripe a la que hay que redirigir para pagar. En el resto de casos, null.",
                example = "https://checkout.stripe.com/c/pay/cs_test_a1b2c3")
        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        String urlPago) {

    // Metodo para convertir un objeto Aportacion a AportacionDTO
    public static AportacionDTO from(Aportacion aportacion) {
        return from(aportacion, null);
    }

    // urlPago solo se pasa al crear una aportación con tarjeta
    public static AportacionDTO from(Aportacion aportacion, String urlPago) {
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
                aportacion.getFechaConfirmacion(),
                urlPago
        );
    }
}
