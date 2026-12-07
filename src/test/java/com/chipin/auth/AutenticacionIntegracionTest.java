package com.chipin.auth;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Duration;

import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests de extremo a extremo de la autenticación: las peticiones pasan por la cadena de filtros real
 * (JwtAuthenticationFilter, JwtAuthenticationEntryPoint), los controllers, ErrorController y el Postgres local
 * (docker compose up -d). Usan los usuarios de src/main/resources/sql (John 1, Jane 2, Alice 3; contraseña 1234).
 * MockMvc se ejecuta en el hilo del test, así que @Transactional deshace todo al terminar cada test.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AutenticacionIntegracionTest {
    private static final String JOHN = "john.doe@example.com";
    private static final String JANE = "jane.smith@example.com";
    private static final String ALICE = "alice.johnson@example.com";
    private static final String PASSWORD = "1234";
    private static final String REFRESH_TOKEN = "Refresh-Token";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private KeyPair keyPair;

    /** Access token ("Bearer …") y refresh token devueltos en las cabeceras. */
    private record Sesion(String accessToken, String refreshToken) {
        static Sesion de(MvcResult resultado) {
            return new Sesion(
                    resultado.getResponse().getHeader(HttpHeaders.AUTHORIZATION),
                    resultado.getResponse().getHeader(REFRESH_TOKEN));
        }
    }

    private ResultActions postTokens(String email, String password) throws Exception {
        String body = """
                {"email": "%s", "password": "%s"}
                """.formatted(email, password);
        return mockMvc.perform(post("/tokens").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private Sesion login(String email) throws Exception {
        return Sesion.de(postTokens(email, PASSWORD).andExpect(status().isNoContent()).andReturn());
    }

    private ResultActions renovar(String refreshToken) throws Exception {
        return mockMvc.perform(post("/refresh-tokens").header(REFRESH_TOKEN, refreshToken));
    }

    private ResultActions getUsuarios(String authorization) throws Exception {
        return mockMvc.perform(get("/usuarios").header(HttpHeaders.AUTHORIZATION, authorization));
    }

    /** Comprueba que es un 401 en formato Problem Details, generado por ErrorController. */
    private static void esNoAutenticado(ResultActions resultado) throws Exception {
        resultado
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.title").value("No autenticado"));
    }

    // --- Login: POST /tokens ---

    @Test
    void loginCorrectoDevuelveLosTokensEnCabecerasSinCuerpo() throws Exception {
        postTokens(JOHN, PASSWORD)
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.AUTHORIZATION, startsWith("Bearer ")))
                .andExpect(header().exists(REFRESH_TOKEN))
                .andExpect(content().string(""));
    }

    @Test
    void loginConContrasenaIncorrectaDa401() throws Exception {
        esNoAutenticado(postTokens(JOHN, "incorrecta"));
    }

    @Test
    void loginConEmailInexistenteDaElMismo401QueConContrasenaIncorrecta() throws Exception {
        // Mismo mensaje en los dos casos: el login no revela qué emails están registrados
        ResultActions contrasenaIncorrecta = postTokens(JOHN, "incorrecta");
        ResultActions emailInexistente = postTokens("nadie@test.com", PASSWORD);

        esNoAutenticado(emailInexistente);
        assertEquals(
                contrasenaIncorrecta.andReturn().getResponse().getContentAsString(),
                emailInexistente.andReturn().getResponse().getContentAsString());
    }

    @Test
    void loginConFormatoInvalidoDa400() throws Exception {
        postTokens("noesunemail", "")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    // --- Acceso a rutas protegidas ---

    @Test
    void tokenValidoDa200() throws Exception {
        Sesion john = login(JOHN);

        getUsuarios(john.accessToken()).andExpect(status().isOk());
    }

    @Test
    void sinTokenDa401() throws Exception {
        esNoAutenticado(mockMvc.perform(get("/usuarios")));
    }

    @Test
    void tokenQueNoEsUnJwtDa401() throws Exception {
        esNoAutenticado(getUsuarios("Bearer tokeninvalido"));
    }

    @Test
    void tokenSinPrefijoBearerDa401() throws Exception {
        String jwt = login(JOHN).accessToken().substring("Bearer ".length());

        esNoAutenticado(getUsuarios(jwt));
    }

    @Test
    void tokenCaducadoDa401() throws Exception {
        // Firmado con la clave buena de la aplicación, pero ya caducado
        JwtService jwtCaducado = new JwtService(keyPair, Duration.ofSeconds(-1));

        esNoAutenticado(getUsuarios("Bearer " + jwtCaducado.generateToken(1L)));
    }

    @Test
    void tokenFirmadoConOtraClaveDa401() throws Exception {
        KeyPair otraClave = KeyPairGenerator.getInstance("RSA").generateKeyPair();
        JwtService jwtAjeno = new JwtService(otraClave, Duration.ofMinutes(15));

        esNoAutenticado(getUsuarios("Bearer " + jwtAjeno.generateToken(1L)));
    }

    /**
     * El filtro solo valida la firma y la caducidad; la existencia del usuario la comprueba UsuarioActualResolver.
     * Por eso se prueba con un endpoint que recibe @UsuarioActual (GET /usuarios/{id}/grupos): en los que no lo
     * reciben, como GET /usuarios, el token sigue valiendo hasta que caduca (limitación documentada en DECISIONS).
     */
    @Test
    void tokenDeUsuarioBorradoDa401() throws Exception {
        Sesion alice = login(ALICE);
        mockMvc.perform(delete("/usuarios/3").header(HttpHeaders.AUTHORIZATION, alice.accessToken()))
                .andExpect(status().isNoContent());

        esNoAutenticado(
                mockMvc.perform(get("/usuarios/3/grupos").header(HttpHeaders.AUTHORIZATION, alice.accessToken())));
        // Al borrar el usuario se borran sus refresh tokens: tampoco puede renovar la sesión
        esNoAutenticado(renovar(alice.refreshToken()));
    }

    @Test
    void usuarioAutenticadoSinPermisoDa403Y401NoSeConfunde() throws Exception {
        Sesion jane = login(JANE);

        mockMvc.perform(delete("/usuarios/1").header(HttpHeaders.AUTHORIZATION, jane.accessToken()))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Sin permiso"));
    }

    @Test
    void rutasPublicasNoPidenToken() throws Exception {
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }

    // --- Refresh token: POST /refresh-tokens ---

    @Test
    void renovarDevuelveTokensNuevosQueFuncionan() throws Exception {
        Sesion login = login(JOHN);

        Sesion renovada = Sesion.de(renovar(login.refreshToken())
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.AUTHORIZATION, startsWith("Bearer ")))
                .andExpect(header().exists(REFRESH_TOKEN))
                .andReturn());

        assertNotEquals(login.refreshToken(), renovada.refreshToken());
        getUsuarios(renovada.accessToken()).andExpect(status().isOk());
    }

    @Test
    void reutilizarUnRefreshTokenRotadoRevocaTodaLaSesion() throws Exception {
        Sesion login = login(JOHN);
        Sesion renovada = Sesion.de(renovar(login.refreshToken()).andReturn());

        // Reutilizar el ya rotado se trata como robo: 401 y se revocan todos los del usuario
        esNoAutenticado(renovar(login.refreshToken()));
        esNoAutenticado(renovar(renovada.refreshToken()));
    }

    @Test
    void renovarSinCabeceraOConTokenInventadoDa401() throws Exception {
        esNoAutenticado(mockMvc.perform(post("/refresh-tokens")));
        esNoAutenticado(renovar("noexiste"));
    }

    // --- Logout: DELETE /refresh-tokens ---

    @Test
    void logoutInvalidaElRefreshTokenYEsIdempotente() throws Exception {
        Sesion john = login(JOHN);

        mockMvc.perform(delete("/refresh-tokens").header(REFRESH_TOKEN, john.refreshToken()))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/refresh-tokens").header(REFRESH_TOKEN, john.refreshToken()))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/refresh-tokens").header(REFRESH_TOKEN, "noexiste"))
                .andExpect(status().isNoContent());

        esNoAutenticado(renovar(john.refreshToken()));
    }

    @Test
    void logoutSinCabeceraDa401() throws Exception {
        esNoAutenticado(mockMvc.perform(delete("/refresh-tokens")));
    }
}
