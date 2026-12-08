package com.chipin.regalo;

import org.springframework.data.jpa.repository.JpaRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface AlertaPrecioRepository extends JpaRepository<AlertaPrecio, Long> {
    boolean existsByRegaloIdAndUsuarioId(Long regaloId, Long usuarioId);

    List<AlertaPrecio> findByRegaloIdAndUsuarioId(Long regaloId, Long usuarioId);

    Optional<AlertaPrecio> findByIdAndRegaloId(Long id, Long regaloId);

    void deleteByRegaloId(Long regaloId);

    void deleteByUsuarioId(Long usuarioId);

    List<AlertaPrecio> findByRegaloIdAndActivaTrueAndFechaDisparoIsNullAndPrecioUmbralGreaterThanEqual(
            Long regaloId, BigDecimal precio);

    void deleteByUsuarioIdAndRegaloGrupoId(Long usuarioId, Long grupoId);
}
