package com.chipin.aportacion;

import com.chipin.auth.SinPermisoException;
import com.chipin.grupo.EstadoGrupo;
import com.chipin.grupo.Grupo;
import com.chipin.grupo.GrupoDTO;
import com.chipin.grupo.GrupoNoAbiertoException;
import com.chipin.grupo.GrupoNoEncontradoException;
import com.chipin.grupo.GrupoRepository;
import com.chipin.grupo.GrupoService;
import com.chipin.patch.OperacionPatch;
import com.chipin.patch.PatchInvalidoException;
import com.chipin.pago.PagoNoDisponibleException;
import com.chipin.pago.PasarelaPago;
import com.chipin.pago.SesionPago;
import com.chipin.patch.TipoOperacionPatch;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.node.StringNode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests de integración contra el Postgres local (docker compose up -d).
 * Parten de los datos de src/main/resources/sql: el grupo 1 (ABIERTO) lo creó John (1) y Jane (2) es miembro;
 * Alice (3) no está en ningún grupo. El grupo 1 tiene 4 aportaciones de John (aportaciones.sql), una por estado:
 * seed-1 CONFIRMADA (30 €), seed-2 MARCADA_PAGADA (15 €), seed-3 PENDIENTE (10 €) y seed-4 RECHAZADA (5 €).
 * Cada test va en una transacción que se deshace al terminar, así que no se pisan entre ellos.
 */
@SpringBootTest
@Transactional
class AportacionServiceTest {
    private static final Long GRUPO = 1L;
    private static final Long JOHN = 1L;
    private static final Long JANE = 2L;
    private static final Long ALICE = 3L;
    private static final Long INEXISTENTE = 999L;

    // Stripe simulado: los tests no llaman a la pasarela de verdad
    @MockitoBean
    private PasarelaPago pasarelaPago;

    @Autowired
    private AportacionService aportacionService;

    @Autowired
    private AportacionRepository aportacionRepository;

    @Autowired
    private GrupoService grupoService;

    @Autowired
    private GrupoRepository grupoRepository;

    private static AportacionDTO datos(String importe, MetodoPago metodo) {
        return new AportacionDTO(null, null, null, new BigDecimal(importe), metodo, "Mi parte", null, null, null, null, null);
    }

    private static AportacionDTO manual(String importe) {
        return datos(importe, MetodoPago.MANUAL);
    }

    private static List<OperacionPatch> estado(String estado) {
        return List.of(new OperacionPatch(TipoOperacionPatch.REPLACE, "/estado", StringNode.valueOf(estado)));
    }

    // Id de una aportación del seed por su clave, para no depender del orden de inserción
    private Long seed(int numero) {
        return aportacionRepository.findByClaveIdempotencia("seed-" + numero).orElseThrow().getId();
    }

    private Aportacion aportacion(Long id) {
        return aportacionRepository.findById(id).orElseThrow();
    }

    private Grupo grupo() {
        return grupoRepository.findById(GRUPO).orElseThrow();
    }

    // Un grupo nuevo de John con Jane como miembro
    private GrupoDTO otroGrupo() throws Exception {
        GrupoDTO otro = grupoService.create(new GrupoDTO(null, "Otro grupo", null, new BigDecimal("50.00"), null,
                null, null, LocalDate.now().plusMonths(1), null, null, null, null), JOHN);
        grupoService.join(otro.codigoInvitacion(), JANE);
        return otro;
    }

    // Aportación nueva de Jane en el grupo 1, ya marcada como pagada
    private Long aportacionDeJaneMarcada() throws Exception {
        Long id = aportacionService.create(GRUPO, manual("20.00"), "test-jane", JANE).aportacionDTO().id();
        aportacionService.patch(GRUPO, id, estado("MARCADA_PAGADA"), JANE);
        return id;
    }

    // --- create ---

    @Test
    void createGuardaUnaAportacionPendienteDelUsuarioDelToken() throws Exception {
        AportacionService.ResultadoCrear resultado =
                aportacionService.create(GRUPO, manual("25.50"), "test-1", JANE);

        assertTrue(resultado.creada());
        AportacionDTO creada = resultado.aportacionDTO();
        assertNotNull(creada.id());
        assertEquals(GRUPO, creada.grupoId());
        assertEquals(JANE, creada.usuarioId());
        assertEquals(0, new BigDecimal("25.50").compareTo(creada.importe()));
        assertEquals(MetodoPago.MANUAL, creada.metodo());
        assertEquals("Mi parte", creada.comentario());
        assertEquals(EstadoAportacion.PENDIENTE, creada.estado());
        assertNotNull(creada.fechaCreacion());
        assertNull(creada.fechaMarcadoPagado());
        assertNull(creada.fechaConfirmacion());
        assertEquals("test-1", aportacion(creada.id()).getClaveIdempotencia());
    }

    @Test
    void createConLaMismaClaveDevuelveLaExistenteSinDuplicar() throws Exception {
        AportacionDTO primera = aportacionService.create(GRUPO, manual("25.50"), "test-1", JANE).aportacionDTO();
        long total = aportacionRepository.count();

        AportacionService.ResultadoCrear reintento =
                aportacionService.create(GRUPO, manual("25.50"), "test-1", JANE);

        assertFalse(reintento.creada());
        assertEquals(primera.id(), reintento.aportacionDTO().id());
        assertEquals(total, aportacionRepository.count());
    }

    @Test
    void createVariasVecesConClavesDistintasCreaVariasAportaciones() throws Exception {
        // Un miembro puede aportar más de una vez
        Long primera = aportacionService.create(GRUPO, manual("10.00"), "test-1", JANE).aportacionDTO().id();
        Long segunda = aportacionService.create(GRUPO, manual("10.00"), "test-2", JANE).aportacionDTO().id();

        assertNotEquals(primera, segunda);
    }

    @Test
    void createConUnaClaveDeOtroUsuarioLanza409() {
        // seed-1 es de John
        assertThrows(ClaveIdempotenciaEnUsoException.class,
                () -> aportacionService.create(GRUPO, manual("10.00"), "seed-1", JANE));
    }

    @Test
    void createConUnaClaveUsadaEnOtroGrupoLanza409() throws Exception {
        // Mismo usuario (John), pero seed-1 es del grupo 1
        GrupoDTO otro = otroGrupo();

        assertThrows(ClaveIdempotenciaEnUsoException.class,
                () -> aportacionService.create(otro.id(), manual("30.00"), "seed-1", JOHN));
    }

    @Test
    void createAutomaticoCreaElPagoEnStripeYDevuelveSuUrl() throws Exception {
        when(pasarelaPago.crearSesion(any())).thenReturn(new SesionPago("cs_test_1", "https://stripe.test/cs_test_1"));

        AportacionService.ResultadoCrear resultado =
                aportacionService.create(GRUPO, datos("10.00", MetodoPago.AUTOMATICO), "test-1", JANE);

        assertTrue(resultado.creada());
        assertEquals(EstadoAportacion.PENDIENTE, resultado.aportacionDTO().estado());
        assertEquals("https://stripe.test/cs_test_1", resultado.aportacionDTO().urlPago());
        assertEquals("cs_test_1", aportacion(resultado.aportacionDTO().id()).getReferenciaExterna());
    }

    @Test
    void createAutomaticoRepetidoDevuelveLaMismaUrlSinCrearOtroPago() throws Exception {
        when(pasarelaPago.crearSesion(any())).thenReturn(new SesionPago("cs_test_1", "https://stripe.test/cs_test_1"));
        when(pasarelaPago.urlSesion("cs_test_1")).thenReturn("https://stripe.test/cs_test_1");
        Long id = aportacionService.create(GRUPO, datos("10.00", MetodoPago.AUTOMATICO), "test-1", JANE)
                .aportacionDTO().id();

        AportacionService.ResultadoCrear repetida =
                aportacionService.create(GRUPO, datos("10.00", MetodoPago.AUTOMATICO), "test-1", JANE);

        assertFalse(repetida.creada());
        assertEquals(id, repetida.aportacionDTO().id());
        assertEquals("https://stripe.test/cs_test_1", repetida.aportacionDTO().urlPago());
    }

    @Test
    void createAutomaticoSinStripeLanza503() throws Exception {
        when(pasarelaPago.crearSesion(any())).thenThrow(new PagoNoDisponibleException("Sin clave"));

        assertThrows(PagoNoDisponibleException.class,
                () -> aportacionService.create(GRUPO, datos("10.00", MetodoPago.AUTOMATICO), "test-1", JANE));
    }

    @Test
    void createManualNoUsaStripeNiDevuelveUrl() throws Exception {
        AportacionDTO creada = aportacionService.create(GRUPO, manual("10.00"), "test-1", JANE).aportacionDTO();

        assertNull(creada.urlPago());
        verify(pasarelaPago, never()).crearSesion(any());
    }

    @Test
    void createComoNoMiembroLanza403() {
        assertThrows(SinPermisoException.class,
                () -> aportacionService.create(GRUPO, manual("10.00"), "test-1", ALICE));
    }

    @Test
    void createEnGrupoInexistenteLanza404YNo403() {
        assertThrows(GrupoNoEncontradoException.class,
                () -> aportacionService.create(INEXISTENTE, manual("10.00"), "test-1", ALICE));
    }

    @Test
    void createConElGrupoCerradoLanza409() {
        grupo().setEstado(EstadoGrupo.CERRADO);

        assertThrows(GrupoNoAbiertoException.class,
                () -> aportacionService.create(GRUPO, manual("10.00"), "test-1", JANE));
        assertTrue(aportacionRepository.findByClaveIdempotencia("test-1").isEmpty());
    }

    @Test
    void createReintentandoConElGrupoYaCerradoDevuelveLaOriginal() throws Exception {
        Long id = aportacionService.create(GRUPO, manual("10.00"), "test-1", JANE).aportacionDTO().id();
        grupo().setEstado(EstadoGrupo.CERRADO);

        // La clave se comprueba antes que el estado: el reintento no da 409
        AportacionService.ResultadoCrear reintento =
                aportacionService.create(GRUPO, manual("10.00"), "test-1", JANE);

        assertFalse(reintento.creada());
        assertEquals(id, reintento.aportacionDTO().id());
    }

    // --- getAportaciones ---

    @Test
    void getAportacionesDevuelveLasDeTodosLosMiembros() throws Exception {
        aportacionService.create(GRUPO, manual("10.00"), "test-1", JANE);

        // Jane ve también las 4 de John
        Page<AportacionDTO> pagina = aportacionService.getAportaciones(GRUPO, JANE, PageRequest.of(0, 10));

        assertEquals(5, pagina.getTotalElements());
    }

    @Test
    void getAportacionesPaginaYOrdena() throws Exception {
        Page<AportacionDTO> pagina =
                aportacionService.getAportaciones(GRUPO, JANE, PageRequest.of(0, 2, Sort.by("importe")));

        assertEquals(4, pagina.getTotalElements());
        assertEquals(2, pagina.getTotalPages());
        assertEquals(List.of(seed(4), seed(3)), pagina.map(AportacionDTO::id).getContent());
    }

    @Test
    void getAportacionesSoloDevuelveLasDeEseGrupo() throws Exception {
        GrupoDTO otro = otroGrupo();
        aportacionService.create(otro.id(), manual("10.00"), "test-1", JANE);

        assertEquals(1, aportacionService.getAportaciones(otro.id(), JANE, PageRequest.of(0, 10)).getTotalElements());
        assertEquals(4, aportacionService.getAportaciones(GRUPO, JANE, PageRequest.of(0, 10)).getTotalElements());
    }

    @Test
    void getAportacionesComoNoMiembroLanza403() {
        assertThrows(SinPermisoException.class,
                () -> aportacionService.getAportaciones(GRUPO, ALICE, PageRequest.of(0, 10)));
    }

    @Test
    void getAportacionesDeGrupoInexistenteLanza404() {
        assertThrows(GrupoNoEncontradoException.class,
                () -> aportacionService.getAportaciones(INEXISTENTE, JOHN, PageRequest.of(0, 10)));
    }

    // --- get ---

    @Test
    void getDevuelveLaAportacion() throws Exception {
        AportacionDTO aportacion = aportacionService.get(GRUPO, seed(1), JANE);

        assertEquals(JOHN, aportacion.usuarioId());
        assertEquals(EstadoAportacion.CONFIRMADA, aportacion.estado());
        assertEquals(0, new BigDecimal("30").compareTo(aportacion.importe()));
    }

    @Test
    void getDeUnaAportacionDeOtroGrupoLanza404() throws Exception {
        // Existe, pero no en el grupo de la URL
        GrupoDTO otro = otroGrupo();

        assertThrows(AportacionNoEncontradaException.class, () -> aportacionService.get(otro.id(), seed(1), JANE));
    }

    @Test
    void getDeAportacionInexistenteLanza404() {
        assertThrows(AportacionNoEncontradaException.class, () -> aportacionService.get(GRUPO, INEXISTENTE, JANE));
    }

    @Test
    void getComoNoMiembroLanza403() {
        assertThrows(SinPermisoException.class, () -> aportacionService.get(GRUPO, seed(1), ALICE));
    }

    // --- patch (transiciones de estado) ---

    @Test
    void patchRecorreElFlujoManualHastaConfirmar() throws Exception {
        Long id = aportacionService.create(GRUPO, manual("20.00"), "test-jane", JANE).aportacionDTO().id();

        AportacionDTO marcada = aportacionService.patch(GRUPO, id, estado("MARCADA_PAGADA"), JANE);
        assertEquals(EstadoAportacion.MARCADA_PAGADA, marcada.estado());
        assertNotNull(marcada.fechaMarcadoPagado());
        assertNull(marcada.fechaConfirmacion());

        AportacionDTO confirmada = aportacionService.patch(GRUPO, id, estado("CONFIRMADA"), JOHN);
        assertEquals(EstadoAportacion.CONFIRMADA, confirmada.estado());
        assertNotNull(confirmada.fechaConfirmacion());
        assertEquals(EstadoAportacion.CONFIRMADA, aportacion(id).getEstado());
    }

    @Test
    void patchRechazarNoPoneFechaDeConfirmacion() throws Exception {
        AportacionDTO rechazada = aportacionService.patch(GRUPO, seed(2), estado("RECHAZADA"), JOHN);

        assertEquals(EstadoAportacion.RECHAZADA, rechazada.estado());
        assertNull(rechazada.fechaConfirmacion());
    }

    @Test
    void patchMarcarComoPagadaLaDeOtroLanza403() throws Exception {
        // Ni siquiera el creador puede marcar como pagada la aportación de Jane
        Long id = aportacionService.create(GRUPO, manual("20.00"), "test-jane", JANE).aportacionDTO().id();

        assertThrows(SinPermisoException.class,
                () -> aportacionService.patch(GRUPO, id, estado("MARCADA_PAGADA"), JOHN));
        assertEquals(EstadoAportacion.PENDIENTE, aportacion(id).getEstado());
    }

    @Test
    void patchConfirmarORechazarSinSerCreadorLanza403() throws Exception {
        // Jane no puede confirmar ni rechazar ni siquiera su propia aportación
        Long id = aportacionDeJaneMarcada();

        for (String nuevo : List.of("CONFIRMADA", "RECHAZADA")) {
            assertThrows(SinPermisoException.class,
                    () -> aportacionService.patch(GRUPO, id, estado(nuevo), JANE), nuevo);
        }
        assertEquals(EstadoAportacion.MARCADA_PAGADA, aportacion(id).getEstado());
    }

    @Test
    void patchDeUnaAportacionConTarjetaLanza409() throws Exception {
        when(pasarelaPago.crearSesion(any())).thenReturn(new SesionPago("cs_test_1", "https://stripe.test/cs_test_1"));
        Long id = aportacionService.create(GRUPO, datos("10.00", MetodoPago.AUTOMATICO), "test-1", JANE)
                .aportacionDTO().id();

        assertThrows(AportacionConTarjetaException.class,
                () -> aportacionService.patch(GRUPO, id, estado("MARCADA_PAGADA"), JANE));
        assertThrows(AportacionConTarjetaException.class,
                () -> aportacionService.patch(GRUPO, id, estado("CONFIRMADA"), JOHN));
        assertEquals(EstadoAportacion.PENDIENTE, aportacion(id).getEstado());
    }

    @Test
    void patchConfirmarSinMarcarComoPagadaLanza409() {
        assertThrows(TransicionAportacionNoValidaException.class,
                () -> aportacionService.patch(GRUPO, seed(3), estado("CONFIRMADA"), JOHN));
        assertEquals(EstadoAportacion.PENDIENTE, aportacion(seed(3)).getEstado());
    }

    @Test
    void patchVolverAPendienteLanza409() {
        assertThrows(TransicionAportacionNoValidaException.class,
                () -> aportacionService.patch(GRUPO, seed(2), estado("PENDIENTE"), JOHN));
    }

    @Test
    void patchDesdeUnEstadoFinalLanza409() {
        // CONFIRMADA y RECHAZADA son finales
        assertThrows(TransicionAportacionNoValidaException.class,
                () -> aportacionService.patch(GRUPO, seed(1), estado("RECHAZADA"), JOHN));
        assertThrows(TransicionAportacionNoValidaException.class,
                () -> aportacionService.patch(GRUPO, seed(1), estado("MARCADA_PAGADA"), JOHN));
        assertThrows(TransicionAportacionNoValidaException.class,
                () -> aportacionService.patch(GRUPO, seed(4), estado("CONFIRMADA"), JOHN));
        assertEquals(EstadoAportacion.CONFIRMADA, aportacion(seed(1)).getEstado());
        assertEquals(EstadoAportacion.RECHAZADA, aportacion(seed(4)).getEstado());
    }

    @Test
    void patchConElMismoEstadoNoEsUnaTransicion() throws Exception {
        AportacionDTO resultado = aportacionService.patch(GRUPO, seed(1), estado("CONFIRMADA"), JOHN);

        assertEquals(EstadoAportacion.CONFIRMADA, resultado.estado());
    }

    @Test
    void patchConElGrupoCerradoSiPermiteTransiciones() throws Exception {
        // CERRADO solo impide aportaciones nuevas: las existentes se pueden terminar de gestionar
        grupo().setEstado(EstadoGrupo.CERRADO);

        AportacionDTO confirmada = aportacionService.patch(GRUPO, seed(2), estado("CONFIRMADA"), JOHN);

        assertEquals(EstadoAportacion.CONFIRMADA, confirmada.estado());
    }

    @Test
    void patchConElGrupoCompletadoLanza409() {
        grupo().setEstado(EstadoGrupo.COMPLETADO);

        assertThrows(GrupoCompletadoException.class,
                () -> aportacionService.patch(GRUPO, seed(2), estado("CONFIRMADA"), JOHN));
        assertEquals(EstadoAportacion.MARCADA_PAGADA, aportacion(seed(2)).getEstado());
    }

    @Test
    void patchComoNoMiembroLanza403() {
        assertThrows(SinPermisoException.class,
                () -> aportacionService.patch(GRUPO, seed(2), estado("CONFIRMADA"), ALICE));
    }

    @Test
    void patchDeAportacionInexistenteLanza404() {
        assertThrows(AportacionNoEncontradaException.class,
                () -> aportacionService.patch(GRUPO, INEXISTENTE, estado("CONFIRMADA"), JOHN));
    }

    @Test
    void patchDeGrupoInexistenteLanza404() {
        assertThrows(GrupoNoEncontradoException.class,
                () -> aportacionService.patch(INEXISTENTE, seed(2), estado("CONFIRMADA"), JOHN));
    }

    @Test
    void patchDeOtroCampoLanza400() {
        List<OperacionPatch> importe = List.of(new OperacionPatch(
                TipoOperacionPatch.REPLACE, "/importe", StringNode.valueOf("1000")));

        assertThrows(PatchInvalidoException.class, () -> aportacionService.patch(GRUPO, seed(3), importe, JOHN));
        assertEquals(0, new BigDecimal("10").compareTo(aportacion(seed(3)).getImporte()));
    }

    @Test
    void patchSinPathLanza400() {
        List<OperacionPatch> sinPath = List.of(new OperacionPatch(
                TipoOperacionPatch.REPLACE, null, StringNode.valueOf("CONFIRMADA")));

        assertThrows(PatchInvalidoException.class, () -> aportacionService.patch(GRUPO, seed(2), sinPath, JOHN));
    }

    @Test
    void patchConEstadoNuloOInexistenteLanza400() {
        List<OperacionPatch> quitarEstado =
                List.of(new OperacionPatch(TipoOperacionPatch.REMOVE, "/estado", null));

        assertThrows(PatchInvalidoException.class,
                () -> aportacionService.patch(GRUPO, seed(2), quitarEstado, JOHN));
        assertThrows(PatchInvalidoException.class,
                () -> aportacionService.patch(GRUPO, seed(2), estado("PAGADA"), JOHN));
        assertEquals(EstadoAportacion.MARCADA_PAGADA, aportacion(seed(2)).getEstado());
    }
}
