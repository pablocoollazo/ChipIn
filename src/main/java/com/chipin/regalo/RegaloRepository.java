package com.chipin.regalo;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RegaloRepository extends JpaRepository<Regalo, Long> {

    Optional<Regalo> findByGrupoId(Long grupoId);
}
