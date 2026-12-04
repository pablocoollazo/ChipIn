package com.chipin.auth;

import com.chipin.usuario.Usuario;
import com.chipin.usuario.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests de integración contra el Postgres local (docker compose up -d).
 * Usan a Alice (3) de los datos de src/main/resources/sql. Cada test va en una transacción que se deshace
 * al terminar, salvo el de reutilización, que necesita commits reales (ver su comentario).
 */
@SpringBootTest
@Transactional
class RefreshTokenServiceTest {
    private static final Long ALICE = 3L;

    @Autowired
    private RefreshTokenService refreshTokenService;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    private Usuario alice() {
        return usuarioRepository.findById(ALICE).orElseThrow();
    }

    private List<RefreshToken> activosDeAlice() {
        return refreshTokenRepository.findByUsuarioIdAndFechaRevocacionIsNull(ALICE);
    }

    // --- crear ---

    @Test
    void crearGuardaSoloElHashYCaducaEnSieteDias() {
        String token = refreshTokenService.crear(alice());

        RefreshToken guardado = activosDeAlice().getLast();
        assertNotEquals(token, guardado.getTokenHash());
        assertEquals(64, guardado.getTokenHash().length());
        Instant enSieteDias = Instant.now().plusSeconds(7 * 24 * 3600);
        assertTrue(guardado.getFechaExpiracion().isAfter(enSieteDias.minusSeconds(60)));
        assertTrue(guardado.getFechaExpiracion().isBefore(enSieteDias.plusSeconds(60)));
    }

    // --- renovar ---

    @Test
    void renovarDevuelveTokensNuevosYRevocaElAnterior() throws Exception {
        String original = refreshTokenService.crear(alice());
        RefreshToken entidadOriginal = activosDeAlice().getLast();

        TokensDTO tokens = refreshTokenService.renovar(original);

        assertNotEquals(original, tokens.refreshToken());
        assertEquals(ALICE, jwtService.getUserId(tokens.accessToken()));
        assertTrue(entidadOriginal.estaRevocado());
        // El token nuevo sí sirve para seguir renovando
        assertDoesNotThrow(() -> refreshTokenService.renovar(tokens.refreshToken()));
    }

    @Test
    void renovarConTokenInexistenteLanza401() {
        assertThrows(NoAutenticadoException.class, () -> refreshTokenService.renovar("noexiste"));
    }

    @Test
    void renovarConTokenCaducadoLanza401() {
        String token = refreshTokenService.crear(alice());
        activosDeAlice().getLast().setFechaExpiracion(Instant.now().minusSeconds(1));

        assertThrows(NoAutenticadoException.class, () -> refreshTokenService.renovar(token));
    }

    /**
     * Sin transacción en el test: si la hubiera, todo iría en la misma y no se comprobaría que la revocación
     * masiva se guarda de verdad aunque renovar() lance la excepción (checked, así que Spring no hace rollback).
     * Como aquí sí se hacen commits, al final se borran a mano los refresh tokens de Alice.
     */
    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void renovarConTokenYaRotadoRevocaTodosLosDelUsuario() throws Exception {
        try {
            String original = refreshTokenService.crear(alice());
            String rotado = refreshTokenService.renovar(original).refreshToken();
            String otraSesion = refreshTokenService.crear(alice());

            assertThrows(NoAutenticadoException.class, () -> refreshTokenService.renovar(original));

            assertTrue(activosDeAlice().isEmpty());
            assertThrows(NoAutenticadoException.class, () -> refreshTokenService.renovar(rotado));
            assertThrows(NoAutenticadoException.class, () -> refreshTokenService.renovar(otraSesion));
        } finally {
            transactionTemplate.executeWithoutResult(estado -> refreshTokenRepository.deleteByUsuarioId(ALICE));
        }
    }

    // --- revocar (logout) ---

    @Test
    void revocarInvalidaElTokenParaRenovar() {
        String token = refreshTokenService.crear(alice());

        refreshTokenService.revocar(token);

        assertTrue(activosDeAlice().isEmpty());
        assertThrows(NoAutenticadoException.class, () -> refreshTokenService.renovar(token));
    }

    @Test
    void revocarEsIdempotente() {
        String token = refreshTokenService.crear(alice());
        refreshTokenService.revocar(token);
        RefreshToken revocado = refreshTokenRepository.findAll().stream()
                .filter(t -> t.getUsuario().getId().equals(ALICE) && t.estaRevocado())
                .findFirst()
                .orElseThrow();
        Instant fechaRevocacion = revocado.getFechaRevocacion();

        assertDoesNotThrow(() -> refreshTokenService.revocar(token));
        assertEquals(fechaRevocacion, revocado.getFechaRevocacion());
        assertDoesNotThrow(() -> refreshTokenService.revocar("noexiste"));
    }
}
