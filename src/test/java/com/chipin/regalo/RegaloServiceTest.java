package com.chipin.regalo;

import com.chipin.auth.SinPermisoException;
import com.chipin.grupo.GrupoNoEncontradoException;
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
 * El grupo 1 tiene un regalo a 89.99 €, con 3 precios en su historial y una alerta de Jane.
 * Cada test va en una transacción que se deshace al terminar, así que no se pisan entre ellos.
 */
@SpringBootTest
@Transactional
class RegaloServiceTest {
    private static final Long GRUPO = 1L;
    private static final Long JOHN = 1L;
    private static final Long JANE = 2L;
    private static final Long ALICE = 3L;
    private static final Long INEXISTENTE = 999L;
    private static final String URL = "https://www.amazon.es/dp/B0EXAMPLE";

    @Autowired
    private RegaloService regaloService;

    @Autowired
    private RegaloRepository regaloRepository;

    @Autowired
    private HistorialPrecioRepository historialPrecioRepository;

    @Autowired
    private AlertaPrecioRepository alertaPrecioRepository;

    private static RegaloDTO datos(String url, BigDecimal precio, String moneda) {
        return new RegaloDTO(null, null, url, "Auriculares", null, "Amazon", precio, moneda, null);
    }

    private Regalo regaloDelGrupo() {
        return regaloRepository.findByGrupoId(GRUPO).orElseThrow();
    }

    private List<HistorialPrecio> historial() {
        return historialPrecioRepository.findByRegaloIdOrderByFechaAsc(regaloDelGrupo().getId());
    }

    private AlertaPrecio alertaDeJane() {
        return alertaPrecioRepository
                .findByRegaloIdAndUsuarioId(regaloDelGrupo().getId(), JANE)
                .getFirst();
    }

    // --- get ---

    @Test
    void getComoMiembroDevuelveElRegalo() throws Exception {
        RegaloDTO regalo = regaloService.get(GRUPO, JANE);

        assertEquals(GRUPO, regalo.grupoId());
        assertEquals(URL, regalo.url());
        assertEquals(0, new BigDecimal("89.99").compareTo(regalo.precioActual()));
    }

    @Test
    void getComoNoMiembroLanza403() {
        assertThrows(SinPermisoException.class, () -> regaloService.get(GRUPO, ALICE));
    }

    @Test
    void getDeGrupoInexistenteLanza404YNo403() {
        // Nadie es miembro de un grupo que no existe: si se comprobara antes la pertenencia, saldría 403
        assertThrows(GrupoNoEncontradoException.class, () -> regaloService.get(INEXISTENTE, JOHN));
    }

    @Test
    void getDeGrupoSinRegaloLanza404() throws Exception {
        regaloService.delete(GRUPO, JOHN);

        assertThrows(RegaloNoEncontradoException.class, () -> regaloService.get(GRUPO, JOHN));
    }

    // --- historial de precios ---

    @Test
    void getHistorialPreciosLosDevuelveDelMasAntiguoAlMasReciente() throws Exception {
        List<HistorialPrecioDTO> historial = regaloService.getHistorialPrecios(GRUPO, JANE);

        assertEquals(3, historial.size());
        assertEquals(0, new BigDecimal("109.99").compareTo(historial.get(0).precio()));
        assertEquals(0, new BigDecimal("89.99").compareTo(historial.get(2).precio()));
        assertTrue(historial.get(0).fecha().isBefore(historial.get(1).fecha()));
        assertTrue(historial.get(1).fecha().isBefore(historial.get(2).fecha()));
    }

    @Test
    void getHistorialPreciosComoNoMiembroLanza403() {
        assertThrows(SinPermisoException.class, () -> regaloService.getHistorialPrecios(GRUPO, ALICE));
    }

    @Test
    void getHistorialPreciosDeGrupoInexistenteLanza404() {
        assertThrows(GrupoNoEncontradoException.class, () -> regaloService.getHistorialPrecios(INEXISTENTE, JOHN));
    }

    // --- guardar (PUT) ---

    @Test
    void guardarConOtroPrecioSustituyeElRegaloYAnadeUnPrecioAlHistorial() throws Exception {
        Instant antes = regaloDelGrupo().getFechaUltimaActualizacion();

        RegaloService.ResultadoGuardar resultado =
                regaloService.guardar(GRUPO, datos(URL, new BigDecimal("80.00"), null), JOHN);

        assertFalse(resultado.creado());
        assertEquals(0, new BigDecimal("80.00").compareTo(resultado.regalo().precioActual()));
        assertTrue(resultado.regalo().fechaUltimaActualizacion().isAfter(antes));

        List<HistorialPrecio> historial = historial();
        assertEquals(4, historial.size());
        HistorialPrecio ultimo = historial.get(3);
        assertEquals(0, new BigDecimal("80.00").compareTo(ultimo.getPrecio()));
        // La fila del historial y el regalo comparten el mismo instante
        assertEquals(resultado.regalo().fechaUltimaActualizacion(), ultimo.getFecha());
    }

    @Test
    void guardarConElMismoPrecioConOtraEscalaNoTocaFechaNiHistorial() throws Exception {
        Instant antes = regaloDelGrupo().getFechaUltimaActualizacion();

        // 89.990 y 89.99 son el mismo precio: se compara con compareTo, no con equals
        RegaloService.ResultadoGuardar resultado =
                regaloService.guardar(GRUPO, datos(URL, new BigDecimal("89.990"), null), JOHN);

        assertEquals(antes, resultado.regalo().fechaUltimaActualizacion());
        assertEquals(3, historial().size());
    }

    @Test
    void guardarSinPrecioConElMismoEnlaceConservaElPrecio() throws Exception {
        Instant antes = regaloDelGrupo().getFechaUltimaActualizacion();

        RegaloService.ResultadoGuardar resultado = regaloService.guardar(GRUPO, datos(URL, null, null), JOHN);

        assertEquals(0, new BigDecimal("89.99").compareTo(resultado.regalo().precioActual()));
        assertEquals(antes, resultado.regalo().fechaUltimaActualizacion());
        assertEquals(3, historial().size());
    }

    @Test
    void guardarSinPrecioConOtroEnlacePideElPrecioALaTienda() throws Exception {
        // Los tests usan el proveedor simulado, que da un precio inicial entre 20 y 150 € a cada enlace
        RegaloService.ResultadoGuardar resultado =
                regaloService.guardar(GRUPO, datos("https://www.amazon.es/dp/B0OTRO0001", null, null), JOHN);

        BigDecimal precio = resultado.regalo().precioActual();
        assertNotNull(precio);
        assertTrue(precio.compareTo(new BigDecimal("20")) >= 0 && precio.compareTo(new BigDecimal("150")) < 0);
        assertNotNull(resultado.regalo().fechaUltimaActualizacion());
        assertEquals(4, historial().size());
    }

    @Test
    void guardarConPrecioEnElBodyNoPreguntaALaTienda() throws Exception {
        RegaloService.ResultadoGuardar resultado = regaloService.guardar(
                GRUPO, datos("https://www.amazon.es/dp/B0OTRO0001", new BigDecimal("12.34"), null), JOHN);

        assertEquals(0, new BigDecimal("12.34").compareTo(resultado.regalo().precioActual()));
    }

    @Test
    void guardarSinMonedaUsaEur() throws Exception {
        RegaloService.ResultadoGuardar resultado =
                regaloService.guardar(GRUPO, datos(URL, new BigDecimal("89.99"), null), JOHN);

        assertEquals("EUR", resultado.regalo().moneda());
    }

    @Test
    void guardarEnGrupoSinRegaloLoCreaConSuPrimerPrecio() throws Exception {
        regaloService.delete(GRUPO, JOHN);

        RegaloService.ResultadoGuardar resultado =
                regaloService.guardar(GRUPO, datos(URL, new BigDecimal("85.00"), "USD"), JOHN);

        assertTrue(resultado.creado());
        assertNotNull(resultado.regalo().id());
        assertEquals("USD", resultado.regalo().moneda());
        List<HistorialPrecio> historial = historial();
        assertEquals(1, historial.size());
        assertEquals(0, new BigDecimal("85.00").compareTo(historial.get(0).getPrecio()));
    }

    @Test
    void guardarComoMiembroNoCreadorLanza403YNoCambiaNada() {
        assertThrows(
                SinPermisoException.class,
                () -> regaloService.guardar(GRUPO, datos(URL, new BigDecimal("1.00"), null), JANE));

        assertEquals(0, new BigDecimal("89.99").compareTo(regaloDelGrupo().getPrecioActual()));
        assertEquals(3, historial().size());
    }

    @Test
    void guardarEnGrupoInexistenteLanza404() {
        assertThrows(
                GrupoNoEncontradoException.class,
                () -> regaloService.guardar(INEXISTENTE, datos(URL, new BigDecimal("1.00"), null), JOHN));
    }

    // --- delete ---

    @Test
    void deleteBorraElRegaloSuHistorialYSusAlertas() throws Exception {
        Long regaloId = regaloDelGrupo().getId();
        assertFalse(alertaPrecioRepository.findByRegaloIdAndUsuarioId(regaloId, JANE).isEmpty());

        regaloService.delete(GRUPO, JOHN);

        assertTrue(regaloRepository.findByGrupoId(GRUPO).isEmpty());
        assertTrue(historialPrecioRepository.findByRegaloIdOrderByFechaAsc(regaloId).isEmpty());
        assertTrue(alertaPrecioRepository.findByRegaloIdAndUsuarioId(regaloId, JANE).isEmpty());
    }

    @Test
    void deleteComoMiembroNoCreadorLanza403YNoBorraNada() {
        assertThrows(SinPermisoException.class, () -> regaloService.delete(GRUPO, JANE));

        assertTrue(regaloRepository.findByGrupoId(GRUPO).isPresent());
        assertEquals(3, historial().size());
    }

    @Test
    void deleteDeGrupoSinRegaloLanza404() throws Exception {
        regaloService.delete(GRUPO, JOHN);

        assertThrows(RegaloNoEncontradoException.class, () -> regaloService.delete(GRUPO, JOHN));
    }

    @Test
    void deleteDeGrupoInexistenteLanza404() {
        assertThrows(GrupoNoEncontradoException.class, () -> regaloService.delete(INEXISTENTE, JOHN));
    }

    // --- alertas de precio (la de Jane avisa a 75 €; el regalo está a 89.99 €) ---

    @Test
    void guardarPorDebajoDelUmbralDisparaLaAlerta() throws Exception {
        RegaloService.ResultadoGuardar resultado =
                regaloService.guardar(GRUPO, datos(URL, new BigDecimal("70.00"), null), JOHN);

        // La alerta salta en el mismo instante en que cambia el precio
        assertEquals(resultado.regalo().fechaUltimaActualizacion(), alertaDeJane().getFechaDisparo());
    }

    @Test
    void guardarJustoEnElUmbralDisparaLaAlerta() throws Exception {
        regaloService.guardar(GRUPO, datos(URL, new BigDecimal("75.00"), null), JOHN);

        assertNotNull(alertaDeJane().getFechaDisparo());
    }

    @Test
    void guardarPorEncimaDelUmbralNoDisparaLaAlerta() throws Exception {
        regaloService.guardar(GRUPO, datos(URL, new BigDecimal("80.00"), null), JOHN);

        assertNull(alertaDeJane().getFechaDisparo());
        assertEquals(4, historial().size());
    }

    @Test
    void guardarConElMismoPrecioNoDisparaLaAlerta() throws Exception {
        // Ya estaba por debajo del umbral, pero el precio no cambia: no hay nada que avisar
        alertaDeJane().setPrecioUmbral(new BigDecimal("95.00"));

        regaloService.guardar(GRUPO, datos(URL, new BigDecimal("89.99"), null), JOHN);

        assertNull(alertaDeJane().getFechaDisparo());
        assertEquals(3, historial().size());
    }

    @Test
    void guardarSinPrecioNoDisparaLaAlerta() throws Exception {
        regaloService.guardar(GRUPO, datos(URL, null, null), JOHN);

        assertNull(alertaDeJane().getFechaDisparo());
    }

    @Test
    void unaAlertaYaDisparadaNoVuelveASaltar() throws Exception {
        Instant primerDisparo = Instant.parse("2026-01-01T00:00:00Z");
        alertaDeJane().setFechaDisparo(primerDisparo);

        regaloService.guardar(GRUPO, datos(URL, new BigDecimal("60.00"), null), JOHN);

        assertEquals(primerDisparo, alertaDeJane().getFechaDisparo());
    }

    @Test
    void unaAlertaInactivaNoSalta() throws Exception {
        alertaDeJane().setActiva(false);

        regaloService.guardar(GRUPO, datos(URL, new BigDecimal("60.00"), null), JOHN);

        assertNull(alertaDeJane().getFechaDisparo());
    }

    // --- actualizarPrecio (scheduler) ---

    @Test
    void actualizarPrecioCambiaElPrecioAnadeHistorialYDisparaLaAlerta() {
        Regalo regalo = regaloDelGrupo();
        Instant antes = regalo.getFechaUltimaActualizacion();

        regaloService.actualizarPrecio(regalo.getId(), new BigDecimal("70.00"));

        Regalo actualizado = regaloDelGrupo();
        assertEquals(0, new BigDecimal("70.00").compareTo(actualizado.getPrecioActual()));
        assertTrue(actualizado.getFechaUltimaActualizacion().isAfter(antes));
        List<HistorialPrecio> historial = historial();
        assertEquals(4, historial.size());
        assertEquals(0, new BigDecimal("70.00").compareTo(historial.get(3).getPrecio()));
        assertEquals(actualizado.getFechaUltimaActualizacion(), alertaDeJane().getFechaDisparo());
    }

    @Test
    void actualizarPrecioConElMismoPrecioNoHaceNada() {
        Regalo regalo = regaloDelGrupo();
        Instant antes = regalo.getFechaUltimaActualizacion();

        regaloService.actualizarPrecio(regalo.getId(), new BigDecimal("89.99"));

        assertEquals(antes, regaloDelGrupo().getFechaUltimaActualizacion());
        assertEquals(3, historial().size());
    }

    @Test
    void actualizarPrecioDeRegaloInexistenteNoLanzaNada() {
        // Puede pasar si se borra el regalo mientras corre el scheduler
        assertDoesNotThrow(() -> regaloService.actualizarPrecio(INEXISTENTE, new BigDecimal("70.00")));
    }
}
