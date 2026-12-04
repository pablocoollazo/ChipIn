package com.chipin.auth;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("refresh-tokens")
public class RefreshTokenController {
    private final RefreshTokenService refreshTokenService;

    public RefreshTokenController(RefreshTokenService refreshTokenService) {
        this.refreshTokenService = refreshTokenService;
    }

    @PostMapping
    public ResponseEntity<Void> renovar(@RequestHeader(name = "Refresh-Token", required = false) String refreshToken)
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
    public ResponseEntity<Void> revocar(@RequestHeader(name = "Refresh-Token", required = false) String refreshToken)
            throws NoAutenticadoException {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new NoAutenticadoException("Refresh token no proporcionado");
        }
        refreshTokenService.revocar(refreshToken);
        return ResponseEntity.noContent().build();
    }
}
