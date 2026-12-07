package com.chipin.grupo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UnirseGrupoDTO(
        @Schema(description = "Código introducido para unirse a un grupo.", example = "DEMO2026")
        @NotBlank @Size(max = 12)
        String codigoInvitacion
) {

}
