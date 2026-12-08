package com.chipin.aportacion;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.List;

public interface AportacionRepository extends JpaRepository<Aportacion, Long> {
    // Metemos idempotencia, de forma que si ya existe una aportación con esta clave, se devuelve
    // Esto evita que un reintento de aportación (usa misma clave) quede duplicado cuando ya se aceptara el 1ro
    Optional<Aportacion> findByClaveIdempotencia(String claveIdempotencia);

    // Aportación con tarjeta a la que pertenece una página de pago de Stripe (para el webhook)
    Optional<Aportacion> findByReferenciaExterna(String referenciaExterna);

    // Se busca por id y grupo, de forma que una aportación de otro grupo da 404 aunque exista
    Optional<Aportacion> findByIdAndGrupoId(Long id, Long grupoId);

    // Aportaciones de un grupo paginadas
    Page<Aportacion> findByGrupoId(Long grupoId, Pageable pageable);

    // Para al salir o ser expulsado de un grupo teniendo aportaciones
    boolean existsByGrupoIdAndUsuarioId(Long grupoId, Long usuarioId);

    // Para no borrar un usuario con aportaciones en cualquier grupo (409 en UsuarioService.delete)
    boolean existsByUsuarioId(Long usuarioId);

    // Para no completar un grupo con aportaciones sin resolver (409 en GrupoService.patchGrupo)
    boolean existsByGrupoIdAndEstadoIn(Long grupoId, List<EstadoAportacion> estados);

    // El total recaudado es la suma de las aportaciones confirmadas del grupo (0 si no hay ninguna).
    // Si hacemos stripe, se añadirán las completadas. Coalesce devuelve el primer arg no nulo (importe calculado, 0)
    @Query("select coalesce(sum(a.importe), 0) from Aportacion a "
            + "where a.grupo.id = :grupoId and a.estado = com.chipin.aportacion.EstadoAportacion.CONFIRMADA")
    BigDecimal sumarConfirmadas(@Param("grupoId") Long grupoId);

    // Totales de varios grupos en una sola consulta (para "mis grupos"). Los grupos sin confirmadas no salen
    @Query("select new com.chipin.aportacion.TotalRecaudado(a.grupo.id, sum(a.importe)) from Aportacion a "
            + "where a.grupo.id in :grupoIds and a.estado = com.chipin.aportacion.EstadoAportacion.CONFIRMADA "
            + "group by a.grupo.id")
    List<TotalRecaudado> sumarConfirmadasPorGrupo(@Param("grupoIds") List<Long> grupoIds);
}
