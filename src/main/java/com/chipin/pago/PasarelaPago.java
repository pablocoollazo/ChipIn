package com.chipin.pago;

import com.chipin.aportacion.Aportacion;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

// Lo que la app necesita de la pasarela de pago. Así los servicios no dependen de Stripe y en los tests se simula
@NullMarked
public interface PasarelaPago {
    // Crea la página de pago para una aportación ya guardada (necesita su id)
    SesionPago crearSesion(Aportacion aportacion) throws PagoNoDisponibleException;

    // Url de una página de pago ya creada, o null si ya no se puede pagar (pagada o caducada)
    @Nullable String urlSesion(String idSesion) throws PagoNoDisponibleException;
}
