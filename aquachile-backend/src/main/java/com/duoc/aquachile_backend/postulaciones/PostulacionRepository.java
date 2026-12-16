package com.duoc.aquachile_backend.postulaciones;

import java.util.List;
import java.util.Map;
import java.util.HashMap;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface PostulacionRepository extends JpaRepository<Postulacion, Long>, JpaSpecificationExecutor<Postulacion> {

    /** Trae oferta y candidato en la misma consulta para el listado. */
    @Override
    @EntityGraph(attributePaths = {"oferta", "candidato"})
    List<Postulacion> findAll(Specification<Postulacion> spec, Sort sort);

    boolean existsByOfertaIdAndCandidatoId(Long ofertaId, Long candidatoId);

    long countByOfertaId(Long ofertaId);

    boolean existsByCandidatoId(Long candidatoId);

    boolean existsByCvDriveFileId(String cvDriveFileId);

    long countByEstado(EstadoPostulacion estado);

    /** Postulacion desde la que se creo una solicitud (si la solicitud vino del portal). */
    java.util.Optional<Postulacion> findBySolicitudId(Long solicitudId);

    /** Postulaciones en un estado, de la mas antigua a la mas nueva (para el asistente). */
    List<Postulacion> findTop10ByEstadoOrderByCreadaEnAsc(EstadoPostulacion estado);

    /** Filas [oferta_id, cantidad de postulaciones]. */
    @Query("select p.oferta.id, count(p) from Postulacion p group by p.oferta.id")
    List<Object[]> contarPorOferta();

    default Map<Long, Long> contarPorOfertaMapa() {
        Map<Long, Long> mapa = new HashMap<>();
        for (Object[] fila : contarPorOferta()) {
            mapa.put((Long) fila[0], (Long) fila[1]);
        }
        return mapa;
    }
}
