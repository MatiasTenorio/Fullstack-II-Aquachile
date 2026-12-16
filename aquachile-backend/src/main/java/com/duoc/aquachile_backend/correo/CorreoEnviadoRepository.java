package com.duoc.aquachile_backend.correo;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CorreoEnviadoRepository extends JpaRepository<CorreoEnviado, Long> {

    List<CorreoEnviado> findTop200ByOrderByEnviadoEnDescIdDesc();
}
