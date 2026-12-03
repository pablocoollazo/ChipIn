package com.chipin.regalo;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface HistorialPrecioRepository extends JpaRepository<HistorialPrecio, Long> {
    List<HistorialPrecio> findByRegaloIdOrderByFechaAsc(Long regaloId);

    void deleteByRegaloId(Long regaloId);
}
