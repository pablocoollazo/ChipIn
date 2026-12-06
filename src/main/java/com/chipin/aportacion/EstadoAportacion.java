package com.chipin.aportacion;

import java.util.List;

public enum EstadoAportacion {
    PENDIENTE,
    MARCADA_PAGADA,
    CONFIRMADA,
    RECHAZADA;
    // En el flujo automático se añadirían aquí los estados procesando, completada, fallida y reembolsada

    // Estados que aún pueden cambiar. Un grupo no puede completarse mientras tenga aportaciones en ellos
    // (con Stripe, también PROCESANDO)
    public static final List<EstadoAportacion> SIN_RESOLVER = List.of(PENDIENTE, MARCADA_PAGADA);

    // Metodo que indica/valida que la transición sea válida
    public boolean puedePasarA(EstadoAportacion nuevoEstado) {
        return switch (this) {
            case PENDIENTE -> nuevoEstado == MARCADA_PAGADA;
            case MARCADA_PAGADA -> nuevoEstado == CONFIRMADA || nuevoEstado == RECHAZADA;
            case CONFIRMADA, RECHAZADA -> false; // En caso de añadir stripe, se incluyen aquí sus estados
        };
    }
}

