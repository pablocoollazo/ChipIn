package com.chipin.regalo;

import java.util.Optional;

/**
 * Consulta en la tienda el producto de un regalo. Se usa al enlazarlo (precio inicial, nombre e imagen) y cada mañana
 * en {@link ActualizadorPrecios} (solo el precio). Vacío si no hay nada que consultar, como un enlace de otra tienda.
 */
public interface ProveedorPrecios {
    Optional<FichaProducto> consultar(Regalo regalo);
}
