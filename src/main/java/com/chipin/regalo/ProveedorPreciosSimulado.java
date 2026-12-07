package com.chipin.regalo;

import org.jspecify.annotations.NullMarked;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

@Component
@ConditionalOnProperty(name = "chipin.precios.proveedor", havingValue = "simulado", matchIfMissing = true)
@NullMarked
public class ProveedorPreciosSimulado implements ProveedorPrecios {
    @Override
    public Optional<BigDecimal> consultarPrecio(Regalo regalo) {
        BigDecimal precioActual = regalo.getPrecioActual();
        if (precioActual == null) {
            return Optional.empty();
        }

        var random = ThreadLocalRandom.current();
        double factor = random.nextInt(5) == 0 ? random.nextDouble(0.7, 0.8) : random.nextDouble(0.95, 1.05);

        BigDecimal nuevo = precioActual.multiply(BigDecimal.valueOf(factor)).setScale(2, RoundingMode.HALF_UP);
        return Optional.of(nuevo);
    }
}
