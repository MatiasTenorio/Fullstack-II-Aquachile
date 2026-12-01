package com.duoc.aquachile_backend.ia;

import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AnalisisIaRepository extends JpaRepository<AnalisisIa, Long> {

    @EntityGraph(attributePaths = {"generadoPor", "revisadoPor"})
    Optional<AnalisisIa> findFirstByPostulacionIdOrderByGeneradoEnDesc(Long postulacionId);

    @EntityGraph(attributePaths = {"generadoPor", "revisadoPor"})
    Optional<AnalisisIa> findFirstBySolicitudIdOrderByGeneradoEnDesc(Long solicitudId);
}
