package com.chipin.paginacion;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PaginacionTest {
    private static final Set<String> CAMPOS = Set.of("nombre", "fechaCreacion");

    @Test
    void ordenarSinCamposDevuelveSinOrden() throws OrdenacionNoValidaException {
        assertTrue(Paginacion.ordenar(List.of(), CAMPOS).isUnsorted());
    }

    @Test
    void ordenarRespetaElSentidoYElOrdenDeLosCampos() throws OrdenacionNoValidaException {
        assertEquals(Sort.by(Sort.Order.desc("fechaCreacion"), Sort.Order.asc("nombre")),
                Paginacion.ordenar(List.of("-fechaCreacion", "nombre"), CAMPOS));
    }

    @Test
    void ordenarPorUnCampoNoPermitidoLanzaExcepcion() {
        OrdenacionNoValidaException e = assertThrows(OrdenacionNoValidaException.class,
                () -> Paginacion.ordenar(List.of("nombre", "-passwordHash"), CAMPOS));
        assertEquals("passwordHash", e.getCampo());
    }

    @Test
    void ordenarConSoloUnGuionLanzaExcepcion() {
        assertThrows(OrdenacionNoValidaException.class, () -> Paginacion.ordenar(List.of("-"), CAMPOS));
    }
}
