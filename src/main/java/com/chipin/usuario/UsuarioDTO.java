package com.chipin.usuario;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record UsuarioDTO(
        @Schema(
                description = "Identificador único del usuario",
                accessMode = Schema.AccessMode.READ_ONLY,
                example = "1")
        Long id,

        @Schema(description = "Nombre visible del usuario", example = "Juan Pérez") @NotBlank @Size(max = 100)
        String nombre,

        @Schema(description = "Correo electrónico del usuario", example = "juan.perez@example.com")
        @NotBlank
        @Email
        @Size(max = 150)
        String email,

        @Schema(
                description = "Contraseña del usuario",
                accessMode = Schema.AccessMode.WRITE_ONLY,
                example = "password123")
        @NotBlank
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        @Size(max = 72)
        String password,

        @Schema(description = "Fecha de registro del usuario", accessMode = Schema.AccessMode.READ_ONLY)
        Instant fechaRegistro) {
    public static UsuarioDTO from(Usuario usuario) {
        return new UsuarioDTO(
                usuario.getId(), usuario.getNombre(), usuario.getEmail(), null, usuario.getFechaRegistro());
    }
}
