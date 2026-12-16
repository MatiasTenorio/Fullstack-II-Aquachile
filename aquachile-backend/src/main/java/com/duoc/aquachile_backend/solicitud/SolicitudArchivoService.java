package com.duoc.aquachile_backend.solicitud;

import com.duoc.aquachile_backend.auditoria.RegistroAcciones;
import com.duoc.aquachile_backend.auditoria.TipoAccion;
import com.duoc.aquachile_backend.auth.UsuarioActual;
import com.duoc.aquachile_backend.drive.AlmacenArchivos;
import com.duoc.aquachile_backend.drive.ArchivoDescargado;
import com.duoc.aquachile_backend.drive.ArchivoUtil;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class SolicitudArchivoService {

    private static final Set<String> FORMATOS_CV = Set.of("pdf", "doc", "docx");

    private final SolicitudService solicitudService;
    private final com.duoc.aquachile_backend.carpetas.CarpetaService carpetaService;
    private final com.duoc.aquachile_backend.postulaciones.PostulacionRepository postulacionRepository;
    private final AlmacenArchivos almacen;
    private final RegistroAcciones registro;

    /** Sube el CV a la carpeta del candidato; si ya habia uno, lo reemplaza. */
    @Transactional
    public SolicitudResponse subirCv(Long solicitudId, MultipartFile archivo) {
        String extension = ArchivoUtil.validar(archivo, FORMATOS_CV);
        return guardarCv(solicitudId, ArchivoUtil.leer(archivo, extension), extension);
    }

    /** Guarda un CV ya validado (lo usa tambien la creacion de solicitudes desde una postulacion). */
    @Transactional
    public SolicitudResponse guardarCv(Long solicitudId, byte[] contenido, String extension) {
        Solicitud solicitud = solicitudService.buscarEntidad(solicitudId);
        String carpetaId = carpetaService.carpetaDe(solicitud);
        String nombre = "CV-solicitud-" + solicitud.getId() + "." + extension;
        String anterior = solicitud.getCvDriveFileId();

        String nuevoId = almacen.subir(carpetaId, nombre, ArchivoUtil.contentType(extension), contenido);
        solicitud.setCvDriveFileId(nuevoId);
        solicitud.setCvNombreArchivo(nombre);
        // El CV de la postulacion se conserva: es el original que envio el postulante
        if (anterior != null && !postulacionRepository.existsByCvDriveFileId(anterior)) {
            almacen.eliminar(anterior);
        }
        return solicitudService.aResponse(solicitud);
    }

    /** Reemplazo del CV desde el detalle de la solicitud (queda en el historial de acciones). */
    @Transactional
    public SolicitudResponse reemplazarCv(Long solicitudId, MultipartFile archivo, UsuarioActual actual) {
        SolicitudResponse respuesta = subirCv(solicitudId, archivo);
        Solicitud solicitud = solicitudService.buscarEntidad(solicitudId);
        registro.registrar(actual, TipoAccion.CV_SUBIDO,
                "Subió un CV nuevo a la solicitud " + RegistroAcciones.referencia(solicitud), solicitud);
        return respuesta;
    }

    @Transactional(readOnly = true)
    public ArchivoDescargado descargarCv(Long solicitudId, UsuarioActual actual) {
        Solicitud solicitud = solicitudService.buscarEntidad(solicitudId);
        solicitudService.verificarAcceso(solicitud, actual);
        if (solicitud.getCvDriveFileId() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "La solicitud no tiene CV adjunto");
        }
        return new ArchivoDescargado(solicitud.getCvNombreArchivo(), almacen.descargar(solicitud.getCvDriveFileId()));
    }
}
