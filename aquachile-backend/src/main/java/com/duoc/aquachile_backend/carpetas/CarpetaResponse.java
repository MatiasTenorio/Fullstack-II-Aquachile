package com.duoc.aquachile_backend.carpetas;

import java.time.Instant;
import java.util.List;

/**
 * Contenido de la carpeta privada para mostrarla en la aplicacion. codigo es null en los procesos
 * anteriores a las carpetas por postulacion (sus archivos estan en la carpeta del candidato).
 */
public record CarpetaResponse(String codigo, String nombre, Instant creadaEn, String oferta, List<ArchivoCarpeta> archivos) {

    /** tipo: CV, INFORME o ANOTACIONES. descarga: ruta de la API para bajarlo (con sesion). */
    public record ArchivoCarpeta(String tipo, String etiqueta, String nombre, String descarga) {
    }
}
