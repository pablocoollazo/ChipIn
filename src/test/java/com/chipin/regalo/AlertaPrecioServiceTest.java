package com.chipin.regalo;

import com.chipin.auth.SinPermisoException;
import com.chipin.grupo.Grupo;
import com.chipin.grupo.GrupoNoEncontradoException;
import com.chipin.grupo.GrupoRepository;
import com.chipin.grupo.MiembroGrupo;
import com.chipin.grupo.MiembroGrupoRepository;
import com.chipin.usuario.Usuario;
import com.chipin.usuario.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests de integración contra el Postgres local (docker compose up -d).
 * Parten de los datos de src/main/resources/sql: el grupo 1 lo creó John (1) y Jane (2) es miembro; Alice (3) no.
 * El regalo del grupo 1 tiene una alerta de Jane con umbral 75 €; John no tiene ninguna.
 * Cada test va en una transacción que se deshace al terminar, así que no se pisan entre ellos.
 */
@SpringBootTest
@Transactional
class AlertaPrecioServiceTest {
    private static final Long GRUPO = 1L;
    private static final Long JOHN = 1L;
    private static final Long JANE = 2L;
    private static final Long ALICE = 3L;
    private static final Long INEXISTENTE = 999L;

    @Autowired
    private AlertaPrecioService alertaPrecioService;

    @Autowired
    private RegaloService regaloService;

    @Autowired
    private AlertaPrecioRepository alertaPrecioRepository;

    @Autowired
    private RegaloRepository regaloRepository;

    @Autowired
    private GrupoRepository grupoRepository;

    @Autowired
    private MiembroGrupoRepository miembroGrupoRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    private static AlertaPrecioDTO datos(String umbral, Boolean activa) {
        return new AlertaPrecioDTO(null, null, null, new BigDecimal(umbral), activa, null, null);
    }

    private Long alertaDeJane() {
        Long regaloId = regaloRepository.findByGrupoId(GRUPO).orElseThrow().getId();
        return alertaPrecioRepository.findByRegaloIdAndUsuarioId(regaloId, JANE).getFirst().getId();
    }

    /** Crea un grupo 2 de John, con regalo, y devuelve su id. Se monta con repositorios para no depender de GrupoService. */
    private Long otroGrupoConRegalo() {
        Usuario john = usuarioRepository.getReferenceById(JOHN);
        Grupo grupo = new Grupo();
        grupo.setNombre("Otro bote");
        grupo.setImporteObjetivo(new BigDecimal("50.00"));
        grupo.setCreador(john);
        grupo.setCodigoInvitacion("TEST0002");
        grupo = grupoRepository.save(grupo);
        miembroGrupoRepository.save(new MiembroGrupo(grupo, john));

        Regalo regalo = new Regalo();
        regalo.setGrupo(grupo);
        regalo.setUrl("https://www.example.com/otro");
        regaloRepository.save(regalo);
        return grupo.getId();
    }

    // --- listar ---

    @Test
    void listarDevuelveSoloLasAlertasDelUsuario() throws Exception {
        List<AlertaPrecioDTO> alertas = alertaPrecioService.listar(GRUPO, JANE);

        assertEquals(1, alertas.size());
        assertEquals(JANE, alertas.getFirst().usuarioId());
        assertEquals(0, new BigDecimal("75.00").compareTo(alertas.getFirst().precioUmbral()));
    }

    @Test
    void listarSinAlertasDevuelveListaVacia() throws Exception {
        assertTrue(alertaPrecioService.listar(GRUPO, JOHN).isEmpty());
    }

    @Test
    void listarComoNoMiembroLanza403() {
        assertThrows(SinPermisoException.class, () -> alertaPrecioService.listar(GRUPO, ALICE));
    }

    @Test
    void listarDeGrupoInexistenteLanza404() {
        assertThrows(GrupoNoEncontradoException.class, () -> alertaPrecioService.listar(INEXISTENTE, JOHN));
    }

    @Test
    void listarDeGrupoSinRegaloLanza404() throws Exception {
        regaloService.delete(GRUPO, JOHN);

        assertThrows(RegaloNoEncontradoException.class, () -> alertaPrecioService.listar(GRUPO, JOHN));
    }

    // --- crear ---

    @Test
    void crearGuardaLaAlertaActivaANombreDelUsuarioActual() throws Exception {
        AlertaPrecioDTO creada = alertaPrecioService.crear(GRUPO, datos("70.00", null), JOHN);

        assertNotNull(creada.id());
        assertEquals(JOHN, creada.usuarioId());
        assertTrue(creada.activa());
        assertNotNull(creada.fechaCreacion());
        assertNull(creada.fechaDisparo());
        assertEquals(1, alertaPrecioService.listar(GRUPO, JOHN).size());
    }

    @Test
    void crearIgnoraElUsuarioQueVengaEnElDto() throws Exception {
        AlertaPrecioDTO conOtroUsuario = new AlertaPrecioDTO(
                null, null, JANE, new BigDecimal("70.00"), null, null, Instant.parse("2026-01-01T00:00:00Z"));

        AlertaPrecioDTO creada = alertaPrecioService.crear(GRUPO, conOtroUsuario, JOHN);

        assertEquals(JOHN, creada.usuarioId());
        assertNull(creada.fechaDisparo());
    }

    @Test
    void crearDesactivadaRespetaActiva() throws Exception {
        AlertaPrecioDTO creada = alertaPrecioService.crear(GRUPO, datos("70.00", false), JOHN);

        assertFalse(creada.activa());
    }

    @Test
    void crearSegundaAlertaEnElMismoRegaloLanza409() {
        assertThrows(
                AlertaPrecioDuplicadaException.class,
                () -> alertaPrecioService.crear(GRUPO, datos("60.00", null), JANE));

        assertEquals(1, alertaPrecioRepository.count());
    }

    @Test
    void crearComoNoMiembroLanza403() {
        assertThrows(SinPermisoException.class, () -> alertaPrecioService.crear(GRUPO, datos("60.00", null), ALICE));
    }

    @Test
    void crearEnGrupoSinRegaloLanza404() throws Exception {
        regaloService.delete(GRUPO, JOHN);

        assertThrows(
                RegaloNoEncontradoException.class,
                () -> alertaPrecioService.crear(GRUPO, datos("60.00", null), JOHN));
    }

    // --- get ---

    @Test
    void getDeSuAlertaLaDevuelve() throws Exception {
        AlertaPrecioDTO alerta = alertaPrecioService.get(GRUPO, alertaDeJane(), JANE);

        assertEquals(JANE, alerta.usuarioId());
    }

    @Test
    void getDeAlertaDeOtroMiembroLanza403() {
        Long alertaId = alertaDeJane();

        assertThrows(SinPermisoException.class, () -> alertaPrecioService.get(GRUPO, alertaId, JOHN));
    }

    @Test
    void getDeAlertaInexistenteLanza404() {
        assertThrows(
                AlertaPrecioNoEncontradaException.class, () -> alertaPrecioService.get(GRUPO, INEXISTENTE, JANE));
    }

    @Test
    void getDeAlertaDeOtroGrupoLanza404() throws Exception {
        // La alerta de John existe, pero en el regalo del grupo 1: desde el grupo 2 no se encuentra
        Long otroGrupo = otroGrupoConRegalo();
        Long alertaId = alertaPrecioService.crear(GRUPO, datos("70.00", null), JOHN).id();

        assertThrows(
                AlertaPrecioNoEncontradaException.class, () -> alertaPrecioService.get(otroGrupo, alertaId, JOHN));
    }

    // --- put ---

    @Test
    void putSustituyeUmbralYActiva() throws Exception {
        AlertaPrecioDTO actualizada = alertaPrecioService.put(GRUPO, alertaDeJane(), datos("65.00", false), JANE);

        assertEquals(0, new BigDecimal("65.00").compareTo(actualizada.precioUmbral()));
        assertFalse(actualizada.activa());
    }

    @Test
    void putSinActivaLaDejaActiva() throws Exception {
        Long alertaId = alertaDeJane();
        alertaPrecioService.put(GRUPO, alertaId, datos("65.00", false), JANE);

        AlertaPrecioDTO actualizada = alertaPrecioService.put(GRUPO, alertaId, datos("60.00", null), JANE);

        assertTrue(actualizada.activa());
    }

    @Test
    void putReiniciaLaFechaDeDisparo() throws Exception {
        Long alertaId = alertaDeJane();
        AlertaPrecio disparada = alertaPrecioRepository.findById(alertaId).orElseThrow();
        disparada.setFechaDisparo(Instant.now());
        alertaPrecioRepository.save(disparada);

        AlertaPrecioDTO actualizada = alertaPrecioService.put(GRUPO, alertaId, datos("60.00", null), JANE);

        assertNull(actualizada.fechaDisparo());
    }

    @Test
    void putDeAlertaDeOtroMiembroLanza403YNoLaCambia() {
        Long alertaId = alertaDeJane();

        assertThrows(
                SinPermisoException.class,
                () -> alertaPrecioService.put(GRUPO, alertaId, datos("1.00", null), JOHN));

        AlertaPrecio alerta = alertaPrecioRepository.findById(alertaId).orElseThrow();
        assertEquals(0, new BigDecimal("75.00").compareTo(alerta.getPrecioUmbral()));
    }

    @Test
    void putDeAlertaInexistenteLanza404() {
        assertThrows(
                AlertaPrecioNoEncontradaException.class,
                () -> alertaPrecioService.put(GRUPO, INEXISTENTE, datos("60.00", null), JANE));
    }

    // --- delete ---

    @Test
    void deleteDeSuAlertaLaBorra() throws Exception {
        Long alertaId = alertaDeJane();

        alertaPrecioService.delete(GRUPO, alertaId, JANE);

        assertFalse(alertaPrecioRepository.existsById(alertaId));
    }

    @Test
    void deleteDeAlertaDeOtroMiembroLanza403YNoLaBorra() {
        Long alertaId = alertaDeJane();

        assertThrows(SinPermisoException.class, () -> alertaPrecioService.delete(GRUPO, alertaId, JOHN));

        assertTrue(alertaPrecioRepository.existsById(alertaId));
    }

    @Test
    void deleteDeAlertaInexistenteLanza404() {
        assertThrows(
                AlertaPrecioNoEncontradaException.class,
                () -> alertaPrecioService.delete(GRUPO, INEXISTENTE, JANE));
    }

    // --- disparo al configurar la alerta (el regalo está a 89.99 €) ---

    @Test
    void crearConElPrecioYaPorDebajoDelUmbralDisparaAlMomento() throws Exception {
        AlertaPrecioDTO creada = alertaPrecioService.crear(GRUPO, datos("95.00", null), JOHN);

        assertNotNull(creada.fechaDisparo());
    }

    @Test
    void crearConElUmbralIgualAlPrecioDisparaAlMomento() throws Exception {
        AlertaPrecioDTO creada = alertaPrecioService.crear(GRUPO, datos("89.99", null), JOHN);

        assertNotNull(creada.fechaDisparo());
    }

    @Test
    void crearDesactivadaNoDisparaAunqueSeCumplaElUmbral() throws Exception {
        AlertaPrecioDTO creada = alertaPrecioService.crear(GRUPO, datos("95.00", false), JOHN);

        assertNull(creada.fechaDisparo());
    }

    @Test
    void putConElPrecioYaPorDebajoDelNuevoUmbralDisparaAlMomento() throws Exception {
        AlertaPrecioDTO actualizada = alertaPrecioService.put(GRUPO, alertaDeJane(), datos("95.00", null), JANE);

        assertNotNull(actualizada.fechaDisparo());
    }

    @Test
    void putEnRegaloSinPrecioNoDispara() throws Exception {
        // Un regalo sin precio (la tienda no lo dio): se deja así directamente, porque guardar sin precio lo conserva
        Regalo regalo = regaloRepository.findByGrupoId(GRUPO).orElseThrow();
        regalo.setPrecioActual(null);
        regaloRepository.saveAndFlush(regalo);

        AlertaPrecioDTO actualizada = alertaPrecioService.put(GRUPO, alertaDeJane(), datos("95.00", null), JANE);

        assertNull(actualizada.fechaDisparo());
    }
}
