package com.chipin.grupo;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

// DTO para enviar la información de un grupo sin enviar el objeto
public record GrupoDTO(
        @Schema(description = "Asignado por el servidor. Identificador del grupo.", example = "1")
        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        Long id,

        @Schema(description = "Nombre del grupo.", example = "Cumple de Pablo")
        @NotBlank @Size(max = 100)
        String nombre,

        @Schema(description = "Descripción del grupo.", example = "Grupo creado para el regalo de Pablo.")
        @Size(max = 1000)
        String descripcion,

        @Schema(description = "Importe que se desea alcanzar con el grupo. Dos cifras decimales.",
                example = "120.00")
        @NotNull @Positive @Digits(integer = 8, fraction = 2)
        BigDecimal importeObjetivo,

        @Schema(description = "Asignado por el servidor. Identificador del usuario creador del grupo.",
                example = "1")
        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        Long creadorId,

        @Schema(description = "Asignado por el servidor. Código usado para unirse al grupo.", example = "DEMO2026")
        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        String codigoInvitacion,

        @Schema(description = "Asignado por el servidor. Estado en el que se encuentra el grupo (ABIERTO, " +
                "CERRADO o COMPLETADO). Lo cambia el creador con PATCH.", example = "ABIERTO")
        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        EstadoGrupo estado,

        @Schema(description = "Fecha, asignada por el creador, en la que se termina la recaudación.")
        @FutureOrPresent
        LocalDate fechaLimite,

        @Schema(description = "Asignado por el servidor. Fecha en la que se crea el grupo.")
        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        Instant fechaCreacion,

        @Schema(description = "Asignado por el servidor. Suma del total que se ha recaudado hasta el momento. Solo " +
                "cuentan las confirmadas.")
        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        BigDecimal totalRecaudado) {

    // Metodo para convertir un objeto Grupo a GrupoDTO
    public static GrupoDTO from (Grupo grupo, BigDecimal totalRecaudado) {
        return new GrupoDTO(
                grupo.getId(),
                grupo.getNombre(),
                grupo.getDescripcion(),
                grupo.getImporteObjetivo(),
                grupo.getCreador().getId(),
                grupo.getCodigoInvitacion(),
                grupo.getEstado(),
                grupo.getFechaLimite(),
                grupo.getFechaCreacion(),
                totalRecaudado
        );
    }
}
