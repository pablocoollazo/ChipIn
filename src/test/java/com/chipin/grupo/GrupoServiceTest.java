package com.chipin.grupo;

import com.chipin.aportacion.Aportacion;
import com.chipin.aportacion.AportacionRepository;
import com.chipin.aportacion.EstadoAportacion;
import com.chipin.aportacion.MetodoPago;
import com.chipin.auth.SinPermisoException;
import com.chipin.patch.OperacionPatch;
import com.chipin.patch.PatchInvalidoException;
import com.chipin.patch.TipoOperacionPatch;
import com.chipin.regalo.AlertaPrecioRepository;
import com.chipin.usuario.UsuarioNoEncontradoException;
import com.chipin.usuario.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.DecimalNode;
import tools.jackson.databind.node.IntNode;
import tools.jackson.databind.node.NullNode;
import tools.jackson.databind.node.StringNode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests de integración contra el Postgres local (docker compose up -d).
 * Parten de los datos de src/main/resources/sql: el grupo 1 ("Regalo cumple Ana", código DEMO2026, ABIERTO)
 * lo creó John (1) y Jane (2) es miembro; Alice (3) no está en ningún grupo.
 * El grupo 1 tiene 4 aportaciones de John (aportaciones.sql), una por estado: solo cuenta la CONFIRMADA de 30 €.
 * Cada test va en una transacción que se deshace al terminar, así que no se pisan entre ellos.
 */
@SpringBootTest
@Transactional
class GrupoServiceTest {
    private static final Long GRUPO = 1L;
    private static final String CODIGO = "DEMO2026";
    private static final String NOMBRE = "Regalo cumple Ana";
    private static final Long JOHN = 1L;
    private static final Long JANE = 2L;
    private static final Long ALICE = 3L;
    private static final Long INEXISTENTE = 999L;

    @Autowired
    private GrupoService grupoService;

    @Autowired
    private GrupoRepository grupoRepository;

    @Autowired
    private MiembroGrupoRepository miembroGrupoRepository;

    @Autowired
    private AportacionRepository aportacionRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private AlertaPrecioRepository alertaPrecioRepository;

    private static GrupoDTO datos(String nombre) {
        return new GrupoDTO(null, nombre, "Entre todos", new BigDecimal("50.00"), null, null, null,
                LocalDate.now().plusMonths(1), null, null, null, null);
    }

    private static OperacionPatch replace(String path, JsonNode valor) {
        return new OperacionPatch(TipoOperacionPatch.REPLACE, path, valor);
    }

    private static OperacionPatch remove(String path) {
        return new OperacionPatch(TipoOperacionPatch.REMOVE, path, null);
    }

    private static JsonNode texto(String valor) {
        return StringNode.valueOf(valor);
    }

    private static JsonNode importe(String valor) {
        return DecimalNode.valueOf(new BigDecimal(valor));
    }

    private Grupo grupo() {
        return grupoRepository.findById(GRUPO).orElseThrow();
    }

    private boolean esMiembro(Long grupoId, Long usuarioId) {
        return miembroGrupoRepository.existsById(new MiembroGrupoId(grupoId, usuarioId));
    }

    // Guarda una aportación directamente en el estado indicado, sin pasar por AportacionService
    private void aportar(Long grupoId, Long usuarioId, String importe, EstadoAportacion estado) {
        Aportacion aportacion = new Aportacion();
        aportacion.setGrupo(grupoRepository.findById(grupoId).orElseThrow());
        aportacion.setUsuario(usuarioRepository.findById(usuarioId).orElseThrow());
        aportacion.setImporte(new BigDecimal(importe));
        aportacion.setMetodo(MetodoPago.MANUAL);
        aportacion.setEstado(estado);
        aportacionRepository.save(aportacion);
    }

    // Confirma todas las aportaciones sin resolver del grupo 1 (en el seed, una PENDIENTE y una MARCADA_PAGADA)
    private void resolverAportaciones() {
        aportacionRepository.findByGrupoId(GRUPO, Pageable.unpaged()).forEach(aportacion -> {
            if (aportacion.getEstado() == EstadoAportacion.PENDIENTE
                    || aportacion.getEstado() == EstadoAportacion.MARCADA_PAGADA) {
                aportacion.setEstado(EstadoAportacion.CONFIRMADA);
            }
        });
    }

    // compareTo y no equals: con BigDecimal, 30 y 30.00 no son equals
    private static void assertImporte(String esperado, BigDecimal real) {
        assertEquals(0, new BigDecimal(esperado).compareTo(real), "esperado " + esperado + ", recibido " + real);
    }

    private BigDecimal cuotaDe(Long usuarioId) {
        return miembroGrupoRepository.findById(new MiembroGrupoId(GRUPO, usuarioId)).orElseThrow().getCuotaAsignada();
    }

    // --- create ---

    @Test
    void createGuardaElGrupoAbiertoConCodigoYAlCreadorComoMiembro() throws Exception {
        GrupoDTO creado = grupoService.create(datos("Viaje a Lisboa"), ALICE);

        assertNotNull(creado.id());
        assertNotNull(creado.fechaCreacion());
        assertEquals(ALICE, creado.creadorId());
        assertEquals(EstadoGrupo.ABIERTO, creado.estado());
        // 8 caracteres del alfabeto sin I, O, 0 ni 1
        assertTrue(creado.codigoInvitacion().matches("[A-HJ-NP-Z2-9]{8}"));
        assertTrue(esMiembro(creado.id(), ALICE));
        assertImporte("0", creado.totalRecaudado());
    }

    @Test
    void createConCreadorInexistenteLanza404() {
        assertThrows(UsuarioNoEncontradoException.class, () -> grupoService.create(datos("Nada"), INEXISTENTE));
    }

    // --- join ---

    @Test
    void joinConCodigoValidoUneAlUsuarioConFechaDeUnion() throws Exception {
        MiembroDTO miembro = grupoService.join(CODIGO, ALICE);

        assertEquals(GRUPO, miembro.grupoId());
        assertEquals(ALICE, miembro.usuarioId());
        // Issue #7: con save en vez de saveAndFlush, fechaUnion llegaba a null
        assertNotNull(miembro.fechaUnion());
        assertTrue(esMiembro(GRUPO, ALICE));
    }

    @Test
    void joinConCodigoInexistenteLanza404() {
        assertThrows(CodigoInvitacionNoValidoException.class, () -> grupoService.join("NOEXISTE", ALICE));
    }

    @Test
    void joinAGrupoNoAbiertoLanza409() {
        grupo().setEstado(EstadoGrupo.CERRADO);

        assertThrows(GrupoNoAbiertoException.class, () -> grupoService.join(CODIGO, ALICE));
        assertFalse(esMiembro(GRUPO, ALICE));
    }

    @Test
    void joinSiendoYaMiembroLanza409() {
        assertThrows(YaEsMiembroException.class, () -> grupoService.join(CODIGO, JANE));
    }

    @Test
    void joinDeUsuarioInexistenteLanza404() {
        assertThrows(UsuarioNoEncontradoException.class, () -> grupoService.join(CODIGO, INEXISTENTE));
    }

    // --- get ---

    @Test
    void getComoMiembroDevuelveElGrupo() throws Exception {
        GrupoDTO grupo = grupoService.get(GRUPO, JANE);

        assertEquals(NOMBRE, grupo.nombre());
        assertEquals(JOHN, grupo.creadorId());
        assertEquals(CODIGO, grupo.codigoInvitacion());
        assertEquals(EstadoGrupo.ABIERTO, grupo.estado());
    }

    @Test
    void getSumaEnElTotalSoloLasAportacionesConfirmadas() throws Exception {
        assertImporte("30.00", grupoService.get(GRUPO, JANE).totalRecaudado());

        aportar(GRUPO, JANE, "20.50", EstadoAportacion.CONFIRMADA);
        aportar(GRUPO, JANE, "100", EstadoAportacion.PENDIENTE);
        aportar(GRUPO, JANE, "100", EstadoAportacion.MARCADA_PAGADA);
        aportar(GRUPO, JANE, "100", EstadoAportacion.RECHAZADA);

        assertImporte("50.50", grupoService.get(GRUPO, JANE).totalRecaudado());
    }

    @Test
    void getComoNoMiembroLanza403() {
        assertThrows(SinPermisoException.class, () -> grupoService.get(GRUPO, ALICE));
    }

    @Test
    void getDeGrupoInexistenteLanza404YNo403() {
        // Nadie es miembro de un grupo que no existe: si se comprobara antes la pertenencia, saldría 403
        assertThrows(GrupoNoEncontradoException.class, () -> grupoService.get(INEXISTENTE, ALICE));
    }

    // --- getMiembros y getMiembro ---

    @Test
    void getMiembrosDevuelveATodosLosMiembros() throws Exception {
        List<MiembroDTO> miembros = grupoService.getMiembros(GRUPO, JANE);

        Set<Long> ids = miembros.stream().map(MiembroDTO::usuarioId).collect(Collectors.toSet());
        assertEquals(Set.of(JOHN, JANE), ids);
    }

    @Test
    void getMiembrosComoNoMiembroLanza403() {
        assertThrows(SinPermisoException.class, () -> grupoService.getMiembros(GRUPO, ALICE));
    }

    @Test
    void getMiembrosDeGrupoInexistenteLanza404() {
        assertThrows(GrupoNoEncontradoException.class, () -> grupoService.getMiembros(INEXISTENTE, JOHN));
    }

    @Test
    void getMiembroDevuelveSusDatos() throws Exception {
        MiembroDTO miembro = grupoService.getMiembro(GRUPO, JANE, JOHN);

        assertEquals("Jane Smith", miembro.nombre());
        assertNull(miembro.cuotaAsignada());
        assertNotNull(miembro.fechaUnion());
    }

    @Test
    void getMiembroDeUsuarioQueNoEstaEnElGrupoLanza404() {
        assertThrows(MiembroNoEncontradoException.class, () -> grupoService.getMiembro(GRUPO, ALICE, JOHN));
    }

    @Test
    void getMiembroComoNoMiembroLanza403() {
        assertThrows(SinPermisoException.class, () -> grupoService.getMiembro(GRUPO, JANE, ALICE));
    }

    // --- getGruposDeUsuario (mis grupos) ---

    @Test
    void getGruposDeUsuarioDevuelveSoloLosSuyosPaginados() throws Exception {
        grupoService.create(datos("Aaa cena de empresa"), JOHN);
        grupoService.create(datos("Viaje de Alice"), ALICE);

        Page<GrupoDTO> pagina = grupoService.getGruposDeUsuario(JOHN, JOHN, PageRequest.of(0, 1, Sort.by("nombre")));

        // John está en el grupo 1 y en el que acaba de crear, pero no en el de Alice
        assertEquals(2, pagina.getTotalElements());
        assertEquals(2, pagina.getTotalPages());
        assertEquals("Aaa cena de empresa", pagina.getContent().getFirst().nombre());
    }

    @Test
    void getGruposDeUsuarioDevuelveElTotalDeCadaGrupo() throws Exception {
        GrupoDTO conAportaciones = grupoService.create(datos("Con aportaciones"), JOHN);
        grupoService.create(datos("Sin aportaciones"), JOHN);
        aportar(conAportaciones.id(), JOHN, "12.00", EstadoAportacion.CONFIRMADA);
        aportar(conAportaciones.id(), JOHN, "7.00", EstadoAportacion.PENDIENTE);

        Map<String, BigDecimal> totales = grupoService.getGruposDeUsuario(JOHN, JOHN, PageRequest.of(0, 10))
                .stream()
                .collect(Collectors.toMap(GrupoDTO::nombre, GrupoDTO::totalRecaudado));

        // Cada grupo con su total, aunque se calculen todos en una sola consulta
        assertEquals(3, totales.size());
        assertImporte("30.00", totales.get(NOMBRE));
        assertImporte("12.00", totales.get("Con aportaciones"));
        assertImporte("0", totales.get("Sin aportaciones"));
    }

    @Test
    void getGruposDeUsuarioSinGruposDevuelvePaginaVacia() throws Exception {
        Page<GrupoDTO> pagina = grupoService.getGruposDeUsuario(ALICE, ALICE, PageRequest.of(0, 10));

        assertTrue(pagina.isEmpty());
    }

    @Test
    void getGruposDeOtroUsuarioLanza403() {
        assertThrows(
                SinPermisoException.class, () -> grupoService.getGruposDeUsuario(JANE, JOHN, PageRequest.of(0, 10)));
    }

    @Test
    void getGruposDeUsuarioInexistenteLanza404YNo403() {
        assertThrows(
                UsuarioNoEncontradoException.class,
                () -> grupoService.getGruposDeUsuario(INEXISTENTE, JOHN, PageRequest.of(0, 10)));
    }

    // --- deleteMiembro (salir y expulsar) ---

    @Test
    void deleteMiembroDeUnoMismoLoSacaDelGrupo() throws Exception {
        grupoService.deleteMiembro(GRUPO, JANE, JANE);

        assertFalse(esMiembro(GRUPO, JANE));
        assertTrue(esMiembro(GRUPO, JOHN));
    }

    @Test
    void deleteMiembroPorElCreadorLoExpulsa() throws Exception {
        grupoService.deleteMiembro(GRUPO, JANE, JOHN);

        assertFalse(esMiembro(GRUPO, JANE));
    }

    @Test
    void deleteMiembroSoloLoSacaDeEseGrupo() throws Exception {
        GrupoDTO otro = grupoService.create(datos("Otro grupo"), JOHN);
        grupoService.join(otro.codigoInvitacion(), JANE);

        grupoService.deleteMiembro(otro.id(), JANE, JOHN);

        // Con deleteByUsuarioId se la sacaba de todos sus grupos
        assertFalse(esMiembro(otro.id(), JANE));
        assertTrue(esMiembro(GRUPO, JANE));
    }

    @Test
    void deleteMiembroBorraSusAlertasDePrecioDeEseGrupo() throws Exception {
        // regalos.sql: Jane tiene una alerta en el regalo 1, que es el del grupo 1
        assertTrue(alertaPrecioRepository.existsByRegaloIdAndUsuarioId(1L, JANE));

        grupoService.deleteMiembro(GRUPO, JANE, JANE);

        assertFalse(alertaPrecioRepository.existsByRegaloIdAndUsuarioId(1L, JANE));
    }

    @Test
    void deleteMiembroDeOtroSinSerCreadorLanza403() throws Exception {
        grupoService.join(CODIGO, ALICE);

        assertThrows(SinPermisoException.class, () -> grupoService.deleteMiembro(GRUPO, ALICE, JANE));
        assertTrue(esMiembro(GRUPO, ALICE));
    }

    @Test
    void deleteMiembroConAportacionesLanza409() {
        aportar(GRUPO, JANE, "10.00", EstadoAportacion.PENDIENTE);

        // Ni salir ella misma ni que la expulse el creador
        assertThrows(MiembroConAportacionesException.class, () -> grupoService.deleteMiembro(GRUPO, JANE, JANE));
        assertThrows(MiembroConAportacionesException.class, () -> grupoService.deleteMiembro(GRUPO, JANE, JOHN));
        assertTrue(esMiembro(GRUPO, JANE));
    }

    @Test
    void deleteMiembroConSoloAportacionesRechazadasTambienLanza409() {
        // Cuenta cualquier aportación, no solo las que suman en el bote
        aportar(GRUPO, JANE, "10.00", EstadoAportacion.RECHAZADA);

        assertThrows(MiembroConAportacionesException.class, () -> grupoService.deleteMiembro(GRUPO, JANE, JANE));
    }

    @Test
    void deleteMiembroConAportacionesEnOtroGrupoPuedeSalirDeEste() throws Exception {
        GrupoDTO otro = grupoService.create(datos("Otro grupo"), JOHN);
        grupoService.join(otro.codigoInvitacion(), JANE);
        aportar(otro.id(), JANE, "10.00", EstadoAportacion.CONFIRMADA);

        grupoService.deleteMiembro(GRUPO, JANE, JANE);

        assertFalse(esMiembro(GRUPO, JANE));
        assertTrue(esMiembro(otro.id(), JANE));
    }

    @Test
    void deleteMiembroDelCreadorLanza409() {
        assertThrows(CreadorNoPuedeSalirException.class, () -> grupoService.deleteMiembro(GRUPO, JOHN, JOHN));
        assertTrue(esMiembro(GRUPO, JOHN));
    }

    @Test
    void deleteMiembroComoNoMiembroLanza403() {
        assertThrows(SinPermisoException.class, () -> grupoService.deleteMiembro(GRUPO, JANE, ALICE));
        assertTrue(esMiembro(GRUPO, JANE));
    }

    @Test
    void deleteMiembroDeUsuarioQueNoEstaEnElGrupoLanza404() {
        assertThrows(MiembroNoEncontradoException.class, () -> grupoService.deleteMiembro(GRUPO, ALICE, JOHN));
    }

    @Test
    void deleteMiembroDeGrupoInexistenteLanza404() {
        assertThrows(GrupoNoEncontradoException.class, () -> grupoService.deleteMiembro(INEXISTENTE, JOHN, JOHN));
    }

    // --- patchMiembro (cuota asignada) ---

    @Test
    void patchMiembroAsignaLaCuota() throws Exception {
        MiembroDTO miembro =
                grupoService.patchMiembro(GRUPO, JANE, List.of(replace("/cuotaAsignada", importe("40.00"))), JOHN);

        assertEquals(0, new BigDecimal("40").compareTo(miembro.cuotaAsignada()));
        assertEquals(0, new BigDecimal("40").compareTo(cuotaDe(JANE)));
    }

    @Test
    void patchMiembroConRemoveQuitaLaCuota() throws Exception {
        grupoService.patchMiembro(GRUPO, JANE, List.of(replace("/cuotaAsignada", importe("40.00"))), JOHN);

        MiembroDTO miembro = grupoService.patchMiembro(GRUPO, JANE, List.of(remove("/cuotaAsignada")), JOHN);

        assertNull(miembro.cuotaAsignada());
        assertNull(cuotaDe(JANE));
    }

    @Test
    void patchMiembroSinSerCreadorLanza403() {
        assertThrows(
                SinPermisoException.class,
                () -> grupoService.patchMiembro(GRUPO, JANE, List.of(replace("/cuotaAsignada", importe("1"))), JANE));
        assertNull(cuotaDe(JANE));
    }

    @Test
    void patchMiembroComoNoMiembroLanza403() {
        assertThrows(
                SinPermisoException.class,
                () -> grupoService.patchMiembro(GRUPO, JANE, List.of(replace("/cuotaAsignada", importe("1"))), ALICE));
    }

    @Test
    void patchMiembroDeUsuarioQueNoEstaEnElGrupoLanza404() {
        assertThrows(
                MiembroNoEncontradoException.class,
                () -> grupoService.patchMiembro(GRUPO, ALICE, List.of(replace("/cuotaAsignada", importe("1"))), JOHN));
    }

    @Test
    void patchMiembroDeGrupoInexistenteLanza404() {
        assertThrows(
                GrupoNoEncontradoException.class,
                () -> grupoService.patchMiembro(
                        INEXISTENTE, JANE, List.of(replace("/cuotaAsignada", importe("1"))), JOHN));
    }

    @Test
    void patchMiembroDeOtroCampoLanza400() {
        for (String path : List.of("/nombre", "/usuarioId", "/fechaUnion")) {
            assertThrows(
                    PatchInvalidoException.class,
                    () -> grupoService.patchMiembro(GRUPO, JANE, List.of(replace(path, texto("X"))), JOHN),
                    path);
        }
    }

    @Test
    void patchMiembroConCuotaNoValidaLanza400() {
        // Negativa, cero (@Positive) y con más de dos decimales (@Digits)
        for (String cuota : List.of("-5", "0", "10.555")) {
            assertThrows(
                    PatchInvalidoException.class,
                    () -> grupoService.patchMiembro(
                            GRUPO, JANE, List.of(replace("/cuotaAsignada", importe(cuota))), JOHN),
                    cuota);
        }
        assertNull(cuotaDe(JANE));
    }

    @Test
    void patchMiembroSinPathLanza400() {
        assertThrows(
                PatchInvalidoException.class,
                () -> grupoService.patchMiembro(GRUPO, JANE, List.of(replace(null, importe("1"))), JOHN));
    }

    // --- patchGrupo ---

    @Test
    void patchGrupoCambiaSoloLosCamposIndicados() throws Exception {
        LocalDate nuevaFecha = LocalDate.now().plusMonths(2);

        GrupoDTO resultado = grupoService.patchGrupo(GRUPO, List.of(
                replace("/nombre", texto("Regalo cumple Ana (renombrado)")),
                replace("/descripcion", texto("Ya casi está")),
                replace("/importeObjetivo", importe("200.00")),
                replace("/fechaLimite", texto(nuevaFecha.toString()))), JOHN);

        assertEquals("Regalo cumple Ana (renombrado)", resultado.nombre());
        assertEquals("Ya casi está", resultado.descripcion());
        assertEquals(0, new BigDecimal("200").compareTo(resultado.importeObjetivo()));
        assertEquals(nuevaFecha, resultado.fechaLimite());
        // Lo que no se toca se mantiene
        assertEquals(EstadoGrupo.ABIERTO, resultado.estado());
        assertEquals(CODIGO, resultado.codigoInvitacion());
        assertEquals(JOHN, resultado.creadorId());
        assertImporte("30.00", resultado.totalRecaudado());
        assertEquals("Regalo cumple Ana (renombrado)", grupo().getNombre());
    }

    @Test
    void patchGrupoPoneYQuitaLasPersonasPrevistas() throws Exception {
        GrupoDTO puesto = grupoService.patchGrupo(GRUPO, List.of(replace("/personasPrevistas", IntNode.valueOf(6))), JOHN);
        assertEquals(6, puesto.personasPrevistas());
        assertEquals(6, grupo().getPersonasPrevistas());

        GrupoDTO quitado = grupoService.patchGrupo(GRUPO, List.of(remove("/personasPrevistas")), JOHN);
        assertNull(quitado.personasPrevistas());
    }

    @Test
    void patchGrupoConPersonasPrevistasNoPositivasLanza400() {
        for (int personas : List.of(0, -3)) {
            assertThrows(
                    PatchInvalidoException.class,
                    () -> grupoService.patchGrupo(
                            GRUPO, List.of(replace("/personasPrevistas", IntNode.valueOf(personas))), JOHN),
                    String.valueOf(personas));
        }
    }

    @Test
    void sinImporteObjetivoElObjetivoEsElPrecioDelRegalo() throws Exception {
        // El grupo 1 tiene un regalo a 89.99 € (datos de src/main/resources/sql)
        GrupoDTO resultado = grupoService.patchGrupo(GRUPO, List.of(remove("/importeObjetivo")), JOHN);

        assertNull(resultado.importeObjetivo());
        assertImporte("89.99", resultado.objetivo());
        assertImporte("89.99", grupoService.get(GRUPO, JOHN).objetivo());
    }

    @Test
    void conImporteObjetivoElObjetivoEsEseImporte() throws Exception {
        assertImporte("120.00", grupoService.get(GRUPO, JOHN).objetivo());
    }

    @Test
    void crearSinImporteNiRegaloDejaElObjetivoVacio() throws Exception {
        GrupoDTO sinImporte = new GrupoDTO(null, "Sin meta", null, null, null, null, null, null, null, null, null, null);

        GrupoDTO creado = grupoService.create(sinImporte, JOHN);

        assertNull(creado.importeObjetivo());
        assertNull(creado.objetivo());
    }

    @Test
    void patchGrupoDeTotalRecaudadoLanza400() {
        // Es calculado: no se puede escribir
        assertThrows(
                PatchInvalidoException.class,
                () -> grupoService.patchGrupo(GRUPO, List.of(replace("/totalRecaudado", importe("1000"))), JOHN));
    }

    @Test
    void patchGrupoConRemoveDejaANullLosCamposOpcionales() throws Exception {
        GrupoDTO resultado =
                grupoService.patchGrupo(GRUPO, List.of(remove("/descripcion"), remove("/fechaLimite")), JOHN);

        assertNull(resultado.descripcion());
        assertNull(resultado.fechaLimite());
    }

    @Test
    void patchGrupoSinSerCreadorLanza403() {
        assertThrows(
                SinPermisoException.class,
                () -> grupoService.patchGrupo(GRUPO, List.of(replace("/nombre", texto("Mío"))), JANE));
        assertEquals(NOMBRE, grupo().getNombre());
    }

    @Test
    void patchGrupoComoNoMiembroLanza403() {
        assertThrows(
                SinPermisoException.class,
                () -> grupoService.patchGrupo(GRUPO, List.of(replace("/nombre", texto("Mío"))), ALICE));
    }

    @Test
    void patchGrupoDeGrupoInexistenteLanza404YNo403() {
        assertThrows(
                GrupoNoEncontradoException.class,
                () -> grupoService.patchGrupo(INEXISTENTE, List.of(replace("/nombre", texto("Nada"))), ALICE));
    }

    @Test
    void patchGrupoDeCampoNoModificableLanza400() {
        for (String path : List.of("/id", "/creadorId", "/codigoInvitacion", "/fechaCreacion")) {
            assertThrows(
                    PatchInvalidoException.class,
                    () -> grupoService.patchGrupo(GRUPO, List.of(replace(path, texto("X"))), JOHN),
                    path);
        }
        assertEquals(CODIGO, grupo().getCodigoInvitacion());
    }

    @Test
    void patchGrupoQueLoDejaInvalidoLanza400() {
        List<List<OperacionPatch>> patches = List.of(
                List.of(remove("/nombre")),
                List.of(replace("/nombre", texto(" "))),
                List.of(replace("/importeObjetivo", importe("-10"))),
                List.of(replace("/importeObjetivo", texto("mucho"))));
        for (List<OperacionPatch> patch : patches) {
            assertThrows(
                    PatchInvalidoException.class,
                    () -> grupoService.patchGrupo(GRUPO, patch, JOHN),
                    patch.toString());
        }
        assertEquals(NOMBRE, grupo().getNombre());
    }

    @Test
    void patchGrupoConEstadoNuloOInexistenteLanza400() {
        List<OperacionPatch> operaciones = List.of(
                remove("/estado"),
                replace("/estado", NullNode.getInstance()),
                // CANCELADO se eliminó del enum
                replace("/estado", texto("CANCELADO")));
        for (OperacionPatch operacion : operaciones) {
            assertThrows(
                    PatchInvalidoException.class,
                    () -> grupoService.patchGrupo(GRUPO, List.of(operacion), JOHN),
                    operacion.toString());
        }
        assertEquals(EstadoGrupo.ABIERTO, grupo().getEstado());
    }

    @Test
    void patchGrupoConFechaLimitePasadaLanza400() {
        String ayer = LocalDate.now().minusDays(1).toString();

        assertThrows(
                PatchInvalidoException.class,
                () -> grupoService.patchGrupo(GRUPO, List.of(replace("/fechaLimite", texto(ayer))), JOHN));
    }

    @Test
    void patchGrupoConLaFechaGuardadaYaPasadaPermiteCambiarOtrosCampos() throws Exception {
        // Solo se valida la fecha límite si el patch la cambia
        grupo().setFechaLimite(LocalDate.now().minusDays(1));

        GrupoDTO resultado = grupoService.patchGrupo(GRUPO, List.of(replace("/estado", texto("CERRADO"))), JOHN);

        assertEquals(EstadoGrupo.CERRADO, resultado.estado());
    }

    @Test
    void patchGrupoRecorreLosEstadosEnOrden() throws Exception {
        GrupoDTO cerrado = grupoService.patchGrupo(GRUPO, List.of(replace("/estado", texto("CERRADO"))), JOHN);
        assertEquals(EstadoGrupo.CERRADO, cerrado.estado());

        // Para completarlo no puede quedar ninguna aportación sin resolver en este grupo; las de otros no cuentan
        resolverAportaciones();
        GrupoDTO otro = grupoService.create(datos("Otro grupo"), JOHN);
        aportar(otro.id(), JOHN, "10.00", EstadoAportacion.PENDIENTE);

        GrupoDTO completado =
                grupoService.patchGrupo(GRUPO, List.of(replace("/estado", texto("COMPLETADO"))), JOHN);
        assertEquals(EstadoGrupo.COMPLETADO, completado.estado());
        assertEquals(EstadoGrupo.COMPLETADO, grupo().getEstado());
    }

    @Test
    void patchGrupoConElMismoEstadoNoEsUnaTransicion() throws Exception {
        GrupoDTO resultado = grupoService.patchGrupo(GRUPO, List.of(
                replace("/estado", texto("ABIERTO")),
                replace("/nombre", texto("Mismo estado"))), JOHN);

        assertEquals(EstadoGrupo.ABIERTO, resultado.estado());
        assertEquals("Mismo estado", resultado.nombre());
    }

    @Test
    void patchGrupoSaltandoDeAbiertoACompletadoLanza409YNoAplicaNada() {
        assertThrows(
                TransicionEstadoNoValidaException.class,
                () -> grupoService.patchGrupo(GRUPO, List.of(
                        replace("/nombre", texto("Otro nombre")),
                        replace("/estado", texto("COMPLETADO"))), JOHN));

        // El patch es todo o nada: tampoco cambia el nombre
        assertEquals(NOMBRE, grupo().getNombre());
        assertEquals(EstadoGrupo.ABIERTO, grupo().getEstado());
    }

    @Test
    void patchGrupoACompletadoConAportacionesSinResolverLanza409YNoAplicaNada() {
        grupo().setEstado(EstadoGrupo.CERRADO);

        // Basta con una sola, esté PENDIENTE o MARCADA_PAGADA
        for (EstadoAportacion sinResolver : List.of(EstadoAportacion.PENDIENTE, EstadoAportacion.MARCADA_PAGADA)) {
            resolverAportaciones();
            aportar(GRUPO, JANE, "10.00", sinResolver);

            assertThrows(
                    AportacionesSinResolverException.class,
                    () -> grupoService.patchGrupo(GRUPO, List.of(
                            replace("/nombre", texto("Otro nombre")),
                            replace("/estado", texto("COMPLETADO"))), JOHN),
                    sinResolver.name());
        }
        assertEquals(EstadoGrupo.CERRADO, grupo().getEstado());
        assertEquals(NOMBRE, grupo().getNombre());
    }

    @Test
    void patchGrupoYaCompletadoNoCompruebaLasAportaciones() throws Exception {
        // Un grupo completado antes de existir la regla (con aportaciones sin resolver) se puede seguir editando
        grupo().setEstado(EstadoGrupo.COMPLETADO);

        GrupoDTO resultado = grupoService.patchGrupo(GRUPO, List.of(replace("/nombre", texto("Renombrado"))), JOHN);

        assertEquals("Renombrado", resultado.nombre());
    }

    @Test
    void patchGrupoVolviendoDeCerradoAAbiertoLanza409() {
        grupo().setEstado(EstadoGrupo.CERRADO);

        assertThrows(
                TransicionEstadoNoValidaException.class,
                () -> grupoService.patchGrupo(GRUPO, List.of(replace("/estado", texto("ABIERTO"))), JOHN));
        assertEquals(EstadoGrupo.CERRADO, grupo().getEstado());
    }

    @Test
    void patchGrupoDesdeCompletadoLanza409() {
        grupo().setEstado(EstadoGrupo.COMPLETADO);

        // COMPLETADO es final
        for (String estado : List.of("ABIERTO", "CERRADO")) {
            assertThrows(
                    TransicionEstadoNoValidaException.class,
                    () -> grupoService.patchGrupo(GRUPO, List.of(replace("/estado", texto(estado))), JOHN),
                    estado);
        }
        assertEquals(EstadoGrupo.COMPLETADO, grupo().getEstado());
    }
}
