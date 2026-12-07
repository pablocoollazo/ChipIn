package com.chipin.regalo;

import java.math.BigDecimal;
import java.util.Optional;

public interface ProveedorPrecios {
    Optional<BigDecimal> consultarPrecio(Regalo regalo);
}
