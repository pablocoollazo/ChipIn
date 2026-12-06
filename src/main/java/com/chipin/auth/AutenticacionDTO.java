package com.chipin.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record AutenticacionDTO(
        @Schema(description = "Email del usuario", example = "ana@example.com") @NotBlank @Email
        String email,

        @Schema(description = "Contraseña", example = "1234") @NotBlank
        String password) {}
