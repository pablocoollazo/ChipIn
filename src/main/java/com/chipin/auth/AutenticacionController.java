package com.chipin.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Autenticación", description = "Login, renovación del token y cierre de sesión")
@RestController
@RequestMapping("tokens")
public class AutenticacionController {
    private final AutenticacionService autenticacionService;

    @Autowired
    public AutenticacionController(AutenticacionService autenticacionService) {
        this.autenticacionService = autenticacionService;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @SecurityRequirements({})
    @Operation(
            summary = "Iniciar sesión",
            description =
                    "Público. Devuelve el token de acceso en la cabecera `Authorization` (`Bearer …`) y el refresh"
                            + " token en `Refresh-Token`, sin cuerpo. El token de acceso autentica las peticiones a la"
                            + " API; el refresh token sirve para obtener uno nuevo en `POST /refresh-tokens` cuando"
                            + " caduque.")
    @ApiResponses(
            value = {
                @ApiResponse(
                        responseCode = "204",
                        description = "Login correcto",
                        headers = {
                            @Header(name = "Authorization", description = "Token de acceso: `Bearer <jwt>` (15 min)"),
                            @Header(name = "Refresh-Token", description = "Token para renovar el de acceso (7 días)")
                        }),
                @ApiResponse(
                        responseCode = "400",
                        description = "Datos inválidos",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class))),
                @ApiResponse(
                        responseCode = "401",
                        description = "Credenciales incorrectas",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class)))
            })
    public ResponseEntity<Void> create(@RequestBody @Valid AutenticacionDTO credenciales)
            throws NoAutenticadoException {
        TokensDTO tokens = autenticacionService.login(credenciales);
        return ResponseEntity.noContent()
                .headers(headers -> {
                    headers.setBearerAuth(tokens.accessToken());
                    headers.set("Refresh-Token", tokens.refreshToken());
                })
                .build();
    }
}
