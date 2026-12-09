package com.chipin.aportacion;

import java.util.List;

public enum EstadoAportacion {
    PENDIENTE,
    MARCADA_PAGADA,
    CONFIRMADA,
    RECHAZADA;
    // Las de tarjeta (AUTOMATICO) usan los mismos estados, pero las cambia el aviso de Stripe (StripeService), no el PATCH

    // Estados que aún pueden cambiar. Un grupo no puede completarse mientras tenga aportaciones en ellos
    // (incluidas las de tarjeta pendientes de pagar, que se resuelven solas al pagarse o caducar)
    public static final List<EstadoAportacion> SIN_RESOLVER = List.of(PENDIENTE, MARCADA_PAGADA);

    // Metodo que indica/valida que la transición sea válida
    public boolean puedePasarA(EstadoAportacion nuevoEstado) {
        return switch (this) {
            case PENDIENTE -> nuevoEstado == MARCADA_PAGADA;
            case MARCADA_PAGADA -> nuevoEstado == CONFIRMADA || nuevoEstado == RECHAZADA;
            case CONFIRMADA, RECHAZADA -> false;
        };
    }
}

