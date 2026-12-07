package com.chipin.grupo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.Instant;

// Record para hacer un DTO de MiembroGrupo, para enviar la información de un miembro sin enviar el objeto completo
// No necesita validaciones debido a que el cliente nunca lo envía. Solo se ponen en cuotaAsignada pq puede cambiar
public record MiembroDTO(
        @Schema(description = "Identificador del grupo del que es miembro el usuario.", example = "1")
        Long grupoId,

        @Schema(description = "Identificador del usuario miembro del grupo.", example = "1")
        Long usuarioId,

        @Schema(description = "Nombre del usuario.", example = "Juan Pérez")
        String nombre,

        @Schema(description = "Cuota orientativa asignada por el creador. Null si no tiene.", example = "23.74")
        @Positive @Digits(integer = 8, fraction = 2)
        BigDecimal cuotaAsignada,

        @Schema(description = "Fecha en la que el miembro se unió al grupo.")
        Instant fechaUnion) {

    // Metodo para convertir un objeto MiembroGrupo a MiembroDTO
    public static MiembroDTO from (MiembroGrupo miembro) {
        return new MiembroDTO(
                miembro.getGrupo().getId(),
                miembro.getUsuario().getId(),
                miembro.getUsuario().getNombre(),
                miembro.getCuotaAsignada(),
                miembro.getFechaUnion()
        );
    }
}
