package com.chipin.regalo;

import com.chipin.grupo.EstadoGrupo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RegaloRepository extends JpaRepository<Regalo, Long> {

    Optional<Regalo> findByGrupoId(Long grupoId);

    List<Regalo> findByGrupoEstado(EstadoGrupo estadoGrupo);
}
