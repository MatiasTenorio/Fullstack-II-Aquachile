package com.duoc.aquachile_backend.auth;

/**
 * Expresiones de @PreAuthorize reutilizables por los controladores.
 * Analista: candidatos y creacion de solicitudes. Evaluador: gestiona las solicitudes que tiene asignadas.
 * Administrador: solo gestiona usuarios y roles.
 */
public final class Permisos {

    public static final String SOLO_ANALISTA = "hasRole('ANALISTA_RECLUTAMIENTO')";
    public static final String SOLO_EVALUADOR = "hasRole('PROFESIONAL_EVALUADOR')";
    public static final String SOLO_ADMIN = "hasRole('ADMINISTRADOR')";
    /** Administracion de ofertas laborales. */
    public static final String ANALISTA_O_ADMIN = "hasAnyRole('ANALISTA_RECLUTAMIENTO','ADMINISTRADOR')";
    public static final String SOLO_JEFATURA = "hasRole('JEFATURA')";
    /** Lectura de solicitudes: la jefatura consulta pero no modifica. */
    public static final String CONSULTA_SOLICITUDES =
            "hasAnyRole('ANALISTA_RECLUTAMIENTO','PROFESIONAL_EVALUADOR','JEFATURA')";
    /** Panel de gestion (indicadores por evaluador, carga y atrasos). */
    public static final String GESTION = "hasAnyRole('JEFATURA','ANALISTA_RECLUTAMIENTO')";
    public static final String ANALISTA_O_EVALUADOR =
            "hasAnyRole('ANALISTA_RECLUTAMIENTO','PROFESIONAL_EVALUADOR')";

    private Permisos() {
    }
}
