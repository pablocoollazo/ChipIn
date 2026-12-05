package com.chipin.aportacion;

public enum EstadoAportacion {
    PENDIENTE,
    MARCADA_PAGADA,
    CONFIRMADA,
    RECHAZADA;
    // En el flujo automático se añadirían aquí los estados procesando, completada, fallida y reembolsada

    // Metodo que indica/valida que la transición sea válida
    public boolean puedePasarA(EstadoAportacion nuevoEstado) {
        return switch (this) {
            case PENDIENTE -> nuevoEstado == MARCADA_PAGADA;
            case MARCADA_PAGADA -> nuevoEstado == CONFIRMADA || nuevoEstado == RECHAZADA;
            case CONFIRMADA, RECHAZADA -> false; // En caso de añadir stripe, se incluyen aquí sus estados
        };
    }
}

