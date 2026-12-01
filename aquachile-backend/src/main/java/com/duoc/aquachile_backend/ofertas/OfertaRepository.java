package com.duoc.aquachile_backend.ofertas;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface OfertaRepository extends JpaRepository<Oferta, Long>, JpaSpecificationExecutor<Oferta> {

    Optional<Oferta> findByIdAndEstado(Long id, EstadoOferta estado);

    long countByEstado(EstadoOferta estado);

    List<Oferta> findAllByOrderByActualizadaEnDesc();
}
