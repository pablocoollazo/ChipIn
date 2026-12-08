package com.chipin.regalo;

import com.chipin.grupo.EstadoGrupo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RegaloRepository extends JpaRepository<Regalo, Long> {

    Optional<Regalo> findByGrupoId(Long grupoId);

    List<Regalo> findByGrupoEstado(EstadoGrupo estadoGrupo);

    // Precio del regalo de varios grupos en una sola consulta (para "mis grupos"). Sin regalo o sin precio no salen
    @Query("select new com.chipin.regalo.PrecioRegalo(r.grupo.id, r.precioActual) from Regalo r "
            + "where r.grupo.id in :grupoIds and r.precioActual is not null")
    List<PrecioRegalo> preciosPorGrupo(@Param("grupoIds") List<Long> grupoIds);
}
