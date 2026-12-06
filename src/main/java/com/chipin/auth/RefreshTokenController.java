package com.chipin.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Autenticación", description = "Login, renovación del token y cierre de sesión")
@RestController
@RequestMapping("refresh-tokens")
public class RefreshTokenController {
    private final RefreshTokenService refreshTokenService;

    public RefreshTokenController(RefreshTokenService refreshTokenService) {
        this.refreshTokenService = refreshTokenService;
    }

    @PostMapping
    @SecurityRequirements({})
    @Operation(
            summary = "Renovar token de acceso",
            description =
                    "Público. Recibe el refresh token en la cabecera `Refresh-Token` y devuelve un token de acceso"
                        + " nuevo en `Authorization` (`Bearer …`) y un refresh token nuevo en `Refresh-Token`, sin"
                        + " cuerpo. El refresh token rota: el anterior deja de valer, así que el cliente debe guardar"
                        + " el nuevo.")
    @ApiResponses(
            value = {
                @ApiResponse(
                        responseCode = "204",
                        description = "Renovación correcta",
                        headers = {
                            @Header(
                                    name = "Authorization",
                                    description = "Nuevo token de acceso: `Bearer <jwt>` (15 min)"),
                            @Header(
                                    name = "Refresh-Token",
                                    description = "Nuevo refresh token (7 días); sustituye al anterior")
                        }),
                @ApiResponse(
                        responseCode = "401",
                        description = "Refresh token ausente, inválido o caducado",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class)))
            })
    public ResponseEntity<Void> renovar(
            @Parameter(description = "Refresh token recibido en el login o en la última renovación", required = true)
                    @RequestHeader(name = "Refresh-Token", required = false)
                    String refreshToken)
            throws NoAutenticadoException {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new NoAutenticadoException("Refresh token no proporcionado");
        }
        TokensDTO tokens = refreshTokenService.renovar(refreshToken);
        return ResponseEntity.noContent()
                .headers(headers -> {
                    headers.setBearerAuth(tokens.accessToken());
                    headers.set("Refresh-Token", tokens.refreshToken());
                })
                .build();
    }

    @DeleteMapping
    @SecurityRequirements({})
    @Operation(
            summary = "Cerrar sesión",
            description =
                    "Público. Recibe el refresh token en la cabecera `Refresh-Token` y lo invalida, de modo que no se"
                            + " pueda usar para renovar el token de acceso. Es idempotente: si el token no existe o ya"
                            + " estaba revocado, también devuelve 204. El token de acceso no se puede revocar, pero"
                            + " caduca en 15 minutos. Sin cuerpo.")
    @ApiResponses(
            value = {
                @ApiResponse(responseCode = "204", description = "Cierre de sesión correcto"),
                @ApiResponse(
                        responseCode = "401",
                        description = "Falta la cabecera `Refresh-Token`",
                        content =
                                @Content(
                                        mediaType = "application/problem+json",
                                        schema = @Schema(implementation = ProblemDetail.class)))
            })
    public ResponseEntity<Void> revocar(
            @Parameter(description = "Refresh token a invalidar", required = true)
                    @RequestHeader(name = "Refresh-Token", required = false)
                    String refreshToken)
            throws NoAutenticadoException {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new NoAutenticadoException("Refresh token no proporcionado");
        }
        refreshTokenService.revocar(refreshToken);
        return ResponseEntity.noContent().build();
    }
}
