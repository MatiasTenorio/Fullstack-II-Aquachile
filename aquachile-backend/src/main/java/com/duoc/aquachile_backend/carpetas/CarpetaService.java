package com.duoc.aquachile_backend.carpetas;

import com.duoc.aquachile_backend.candidatos.Candidato;
import com.duoc.aquachile_backend.drive.AlmacenArchivos;
import com.duoc.aquachile_backend.ofertas.Oferta;
import com.duoc.aquachile_backend.postulaciones.Postulacion;
import com.duoc.aquachile_backend.solicitud.Solicitud;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Crea las carpetas privadas (nombre del postulante + codigo unico) y describe su contenido. */
@Service
@RequiredArgsConstructor
public class CarpetaService {

    /** Sin letras o numeros que se confunden (0/O, 1/I/L). */
    private static final String ALFABETO = "23456789ABCDEFGHJKMNPQRSTUVWXYZ";
    private static final SecureRandom AZAR = new SecureRandom();

    private final CarpetaRepository repository;
    private final AlmacenArchivos almacen;

    /** Crea la carpeta en el almacenamiento y su registro. Si el almacenamiento falla, lanza la excepcion. */
    public Carpeta crear(Candidato candidato, Oferta oferta) {
        String codigo = nuevoCodigo();
        String nombre = nombreSeguro(candidato.getNombre()) + " - " + codigo;
        Carpeta carpeta = new Carpeta();
        carpeta.setCodigo(codigo);
        carpeta.setNombre(nombre);
        carpeta.setAlmacenId(almacen.crearCarpeta(nombre));
        carpeta.setCandidato(candidato);
        carpeta.setOferta(oferta);
        return repository.save(carpeta);
    }

    /** Id de almacenamiento de la carpeta de la solicitud; la crea si la solicitud aun no tiene. */
    public String carpetaDe(Solicitud solicitud) {
        if (solicitud.getCarpeta() == null) {
            solicitud.setCarpeta(crear(solicitud.getCandidato(), null));
        }
        return solicitud.getCarpeta().getAlmacenId();
    }

    public CarpetaResponse describir(Postulacion postulacion) {
        Solicitud solicitud = postulacion.getSolicitud();
        List<CarpetaResponse.ArchivoCarpeta> archivos = new ArrayList<>();
        archivos.add(new CarpetaResponse.ArchivoCarpeta("CV", "Currículum", postulacion.getCvNombreArchivo(),
                "/postulaciones/" + postulacion.getId() + "/cv"));
        if (solicitud != null) {
            agregarDeSolicitud(solicitud, archivos);
        }
        return respuesta(postulacion.getCarpeta(), archivos);
    }

    public CarpetaResponse describir(Solicitud solicitud) {
        List<CarpetaResponse.ArchivoCarpeta> archivos = new ArrayList<>();
        if (solicitud.getCvDriveFileId() != null) {
            archivos.add(new CarpetaResponse.ArchivoCarpeta("CV", "Currículum", solicitud.getCvNombreArchivo(),
                    "/solicitudes/" + solicitud.getId() + "/cv"));
        }
        agregarDeSolicitud(solicitud, archivos);
        return respuesta(solicitud.getCarpeta(), archivos);
    }

    private void agregarDeSolicitud(Solicitud solicitud, List<CarpetaResponse.ArchivoCarpeta> archivos) {
        if (solicitud.getInformeDriveFileId() != null) {
            archivos.add(new CarpetaResponse.ArchivoCarpeta("INFORME", "Informe psicolaboral",
                    solicitud.getInformeNombreArchivo(), "/solicitudes/" + solicitud.getId() + "/informe"));
        }
        if (solicitud.getAnotacionesDriveFileId() != null) {
            archivos.add(new CarpetaResponse.ArchivoCarpeta("ANOTACIONES", "Anotaciones o transcripción de la entrevista",
                    solicitud.getAnotacionesNombreArchivo(), "/solicitudes/" + solicitud.getId() + "/anotaciones"));
        }
    }

    private static CarpetaResponse respuesta(Carpeta carpeta, List<CarpetaResponse.ArchivoCarpeta> archivos) {
        if (carpeta == null) {
            return new CarpetaResponse(null, null, null, null, archivos);
        }
        Oferta oferta = carpeta.getOferta();
        return new CarpetaResponse(carpeta.getCodigo(), carpeta.getNombre(), carpeta.getCreadaEn(),
                oferta != null ? oferta.getCargo() : null, archivos);
    }

    private String nuevoCodigo() {
        String codigo;
        do {
            StringBuilder sb = new StringBuilder("AQ-");
            for (int i = 0; i < 6; i++) {
                sb.append(ALFABETO.charAt(AZAR.nextInt(ALFABETO.length())));
            }
            codigo = sb.toString();
        } while (repository.existsByCodigo(codigo));
        return codigo;
    }

    static String nombreSeguro(String nombre) {
        String limpio = nombre == null ? "" : nombre.replaceAll("[\\\\/:*?\"<>|]", "").trim();
        if (limpio.isBlank()) {
            limpio = "Postulante";
        }
        return limpio.length() > 80 ? limpio.substring(0, 80) : limpio;
    }
}
