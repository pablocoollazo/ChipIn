package com.chipin.regalo;

import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;

/**
 * Lo que la tienda dice de un producto: su nombre, su imagen y su precio. Cualquiera puede faltar (la tienda no da
 * nombre, el producto no tiene oferta, la moneda no coincide…).
 */
public record FichaProducto(@Nullable String nombre, @Nullable String imagenUrl, @Nullable BigDecimal precio) {}
