package com.chipin.regalo;

import java.math.BigDecimal;

/** El precio actual del regalo de un grupo, para calcular de una vez el objetivo de varios grupos. */
public record PrecioRegalo(Long grupoId, BigDecimal precio) {}
