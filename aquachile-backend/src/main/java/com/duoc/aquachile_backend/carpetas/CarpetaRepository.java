package com.duoc.aquachile_backend.carpetas;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CarpetaRepository extends JpaRepository<Carpeta, Long> {

    boolean existsByCodigo(String codigo);
}
