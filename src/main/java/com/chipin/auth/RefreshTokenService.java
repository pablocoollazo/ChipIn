package com.chipin.auth;

import com.chipin.usuario.Usuario;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class RefreshTokenService {
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtService jwtService;
    private final Duration ttl;
    private final SecureRandom secureRandom = new SecureRandom();

    public RefreshTokenService(
            RefreshTokenRepository refreshTokenRepository,
            JwtService jwtService,
            @Value("${chipin.jwt.refresh-ttl}") Duration ttl) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.jwtService = jwtService;
        this.ttl = ttl;
    }

    public String crear(Usuario usuario) {
        String token = generarToken();
        String tokenHash = hashear(token);
        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUsuario(usuario);
        refreshToken.setTokenHash(tokenHash);
        refreshToken.setFechaExpiracion(Instant.now().plus(ttl));
        refreshTokenRepository.save(refreshToken);
        return token;
    }

    @Transactional
    public TokensDTO renovar(String refreshToken) throws NoAutenticadoException {
        String tokenHash = hashear(refreshToken);
        RefreshToken refreshTokenEntity = refreshTokenRepository
                .findByTokenHash(tokenHash)
                .orElseThrow(() -> new NoAutenticadoException("Refresh token inválido"));
        if (refreshTokenEntity.estaRevocado()) {
            Long usuarioId = refreshTokenEntity.getUsuario().getId();
            refreshTokenRepository
                    .findByUsuarioIdAndFechaRevocacionIsNull(usuarioId)
                    .forEach(RefreshToken::revocar);
            throw new NoAutenticadoException("Refresh token inválido");
        }
        if (refreshTokenEntity.estaExpirado()) {
            throw new NoAutenticadoException("Refresh token inválido");
        }
        String nuevoAccessToken =
                jwtService.generateToken(refreshTokenEntity.getUsuario().getId());
        String nuevoRefreshToken = crear(refreshTokenEntity.getUsuario());
        refreshTokenEntity.revocar();

        return new TokensDTO(nuevoAccessToken, nuevoRefreshToken);
    }

    @Transactional
    public void revocar(String refreshToken) {
        String tokenHash = hashear(refreshToken);
        refreshTokenRepository.findByTokenHash(tokenHash).ifPresent(RefreshToken::revocar);
    }

    private String generarToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hashear(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }
}
