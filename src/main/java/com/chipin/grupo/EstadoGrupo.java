package com.chipin.grupo;

// Estados de un grupo. Los cambia el creador a mano con PATCH /grupos/{id} y solo avanzan:
// ABIERTO -> CERRADO -> COMPLETADO (sin saltos ni vuelta atrás).
// ABIERTO: acepta nuevos miembros y aportaciones.
// CERRADO: no acepta nuevos miembros ni aportaciones; la recaudación terminó.
// COMPLETADO: el creador da por terminada la compra o actividad. Es final.
public enum EstadoGrupo {
    ABIERTO,
    CERRADO,
    COMPLETADO;

    // Función para comprobar la validez de una transición
    public boolean puedePasarA(EstadoGrupo nuevo) {
        return switch (this) {
            case ABIERTO -> nuevo == CERRADO;
            case CERRADO -> nuevo == COMPLETADO;
            case COMPLETADO -> false;
        };
    }
}
