package com.duoc.aquachile_backend.solicitud;

import com.duoc.aquachile_backend.auditoria.RegistroAcciones;
import com.duoc.aquachile_backend.auditoria.TipoAccion;
import com.duoc.aquachile_backend.auth.UsuarioActual;
import com.duoc.aquachile_backend.carpetas.CarpetaResponse;
import com.duoc.aquachile_backend.carpetas.CarpetaService;
import com.duoc.aquachile_backend.drive.AlmacenArchivos;
import com.duoc.aquachile_backend.drive.ArchivoDescargado;
import com.duoc.aquachile_backend.drive.ArchivoUtil;
import java.time.Instant;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/**
 * Anotaciones o transcripcion de la entrevista, guardadas en la carpeta privada del proceso.
 * Registrar o transcribir una entrevista requiere el consentimiento del candidato: el evaluador debe
 * confirmarlo al subir el archivo y queda constancia de quien lo confirmo y cuando.
 */
@Service
@RequiredArgsConstructor
public class AnotacionesService {

    private static final Set<String> FORMATOS = Set.of("pdf", "doc", "docx", "txt");

    private final SolicitudService solicitudService;
    private final CarpetaService carpetaService;
    private final AlmacenArchivos almacen;
    private final RegistroAcciones registro;

    @Transactional
    public SolicitudResponse subir(Long solicitudId, MultipartFile archivo, boolean autorizado, UsuarioActual actual) {
        Solicitud solicitud = solicitudService.buscarEntidad(solicitudId);
        solicitudService.verificarAcceso(solicitud, actual);
        if (!autorizado) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Confirma que el candidato autorizó registrar o transcribir la entrevista");
        }
        if (solicitud.getEstado() != EstadoSolicitud.EN_PROCESO) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Las anotaciones solo se pueden subir mientras la solicitud está en proceso");
        }
        String extension = ArchivoUtil.validar(archivo, FORMATOS);
        byte[] contenido = ArchivoUtil.leer(archivo, extension);
        String carpetaId = carpetaService.carpetaDe(solicitud);
        String nombre = "Anotaciones entrevista - solicitud " + solicitud.getId() + "." + extension;

        String anterior = solicitud.getAnotacionesDriveFileId();
        solicitud.setAnotacionesDriveFileId(almacen.subir(carpetaId, nombre, ArchivoUtil.contentType(extension), contenido));
        solicitud.setAnotacionesNombreArchivo(nombre);
        solicitud.setAnotacionesAutorizadasEn(Instant.now());
        solicitud.setAnotacionesAutorizadasPor(actual.email());
        if (anterior != null) {
            almacen.eliminar(anterior);
        }
        solicitudService.registrarHistorial(solicitud, solicitud.getEstado(), solicitud.getEstado(),
                "Se guardaron las anotaciones de la entrevista (el candidato autorizó su registro)", actual);
        registro.registrar(actual, TipoAccion.ANOTACIONES_SUBIDAS, (anterior != null ? "Reemplazó" : "Subió")
                + " las anotaciones de la entrevista de la solicitud " + RegistroAcciones.referencia(solicitud), solicitud);
        return solicitudService.aResponse(solicitud);
    }

    @Transactional(readOnly = true)
    public ArchivoDescargado descargar(Long solicitudId, UsuarioActual actual) {
        Solicitud solicitud = solicitudService.buscarEntidad(solicitudId);
        solicitudService.verificarAcceso(solicitud, actual);
        if (solicitud.getAnotacionesDriveFileId() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "La solicitud no tiene anotaciones de la entrevista");
        }
        return new ArchivoDescargado(solicitud.getAnotacionesNombreArchivo(),
                almacen.descargar(solicitud.getAnotacionesDriveFileId()));
    }

    @Transactional(readOnly = true)
    public CarpetaResponse carpeta(Long solicitudId, UsuarioActual actual) {
        Solicitud solicitud = solicitudService.buscarEntidad(solicitudId);
        solicitudService.verificarAcceso(solicitud, actual);
        return carpetaService.describir(solicitud);
    }
}
