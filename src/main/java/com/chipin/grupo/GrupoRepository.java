package com.chipin.grupo;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface GrupoRepository extends JpaRepository<Grupo, Long> {
    // JpaRepository<Entidad (que es la tabla (@Entity) donde se hace la consulta), Tipo de la clave primaria>

    // Optional puede contener UN valor o estar vacío. No usa null, a diferencia de usar 'Grupo' cuando no encuentra
    Optional<Grupo> findByCodigoInvitacion(String codigoInvitacion);

    boolean existsByCodigoInvitacion(String codigoInvitacion);

    boolean existsByCreadorId(Long usuarioId);

    // Como Grupo no tiene una lista de miembros, Spring no es capaz de crear la implement. en ejecucion
    @Query("select g from Grupo g where exists" +
            "(select m from MiembroGrupo m where m.usuario.id = :usuarioId and g = m.grupo )")
    Page<Grupo> findGruposDeMiembro(@Param("usuarioId") Long usuarioId, Pageable pageable);
}
