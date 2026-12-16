import { useEffect, useRef, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import { ApiError, guardarArchivo } from '../services/api';
import { formatearFechaHora } from '../utils/fechas';

const FORMATOS_ANOTACIONES = ['pdf', 'doc', 'docx', 'txt'];
const MAX_BYTES = 5 * 1024 * 1024;

// Carpeta privada del proceso: código único y archivos guardados (CV, informe y anotaciones de la entrevista).
// ruta: '/postulaciones/5' o '/solicitudes/12'. recargar: cambia cuando hay archivos nuevos.
// solicitudId + puedeSubirAnotaciones: el evaluador puede subir las anotaciones o la transcripción,
// confirmando antes que el candidato lo autorizó. onActualizada recibe la solicitud devuelta por el backend.
function CarpetaPrivada({ ruta, recargar, solicitudId, puedeSubirAnotaciones = false, onActualizada }) {
  const { api, descargar } = useAuth();
  const [carpeta, setCarpeta] = useState(null);
  const [error, setError] = useState('');
  const [aviso, setAviso] = useState(null);
  const [autorizado, setAutorizado] = useState(false);
  const [subiendo, setSubiendo] = useState(false);
  const input = useRef(null);

  useEffect(() => {
    let cancelado = false;
    api(`${ruta}/carpeta`)
      .then((datos) => {
        if (!cancelado) setCarpeta(datos);
      })
      .catch((e) => {
        if (!cancelado) setError(e instanceof ApiError ? e.message : 'No se pudo cargar la carpeta.');
      });
    return () => {
      cancelado = true;
    };
  }, [api, ruta, recargar]);

  const bajar = async (archivo) => {
    setAviso(null);
    try {
      const { blob, nombre } = await descargar(archivo.descarga);
      guardarArchivo(blob, nombre ?? archivo.nombre);
    } catch (e) {
      setAviso({ tipo: 'warning', texto: e instanceof ApiError ? e.message : 'No se pudo descargar el archivo.' });
    }
  };

  const subir = async (e) => {
    const archivo = e.target.files?.[0];
    e.target.value = '';
    if (!archivo) return;
    const extension = archivo.name.split('.').pop()?.toLowerCase();
    if (!FORMATOS_ANOTACIONES.includes(extension)) {
      setAviso({ tipo: 'warning', texto: 'Las anotaciones deben ser un archivo PDF, DOC, DOCX o TXT.' });
      return;
    }
    if (archivo.size > MAX_BYTES) {
      setAviso({ tipo: 'warning', texto: 'El archivo no puede superar los 5 MB.' });
      return;
    }
    const datos = new FormData();
    datos.append('archivo', archivo);
    setSubiendo(true);
    setAviso(null);
    try {
      const actualizada = await api(`/solicitudes/${solicitudId}/anotaciones?autorizado=true`, { method: 'POST', body: datos });
      setAviso({ tipo: 'success', texto: 'Anotaciones guardadas en la carpeta privada.' });
      setAutorizado(false);
      onActualizada?.(actualizada);
    } catch (err) {
      setAviso({ tipo: 'warning', texto: err instanceof ApiError ? err.message : 'No se pudieron subir las anotaciones.' });
    } finally {
      setSubiendo(false);
    }
  };

  return (
    <section className="panel mt-4" aria-labelledby="carpeta-titulo">
      <header className="panel-encabezado">
        <h2 id="carpeta-titulo"><i className="bi bi-folder-lock" aria-hidden="true"></i> Carpeta privada</h2>
      </header>
      <div className="panel-cuerpo">
        {error && <div className="alert alert-danger py-2">{error}</div>}
        {carpeta && (
          <>
            {carpeta.codigo ? (
              <p className="small mb-2">
                Código <strong>{carpeta.codigo}</strong>
                {carpeta.oferta && <> · Oferta: {carpeta.oferta}</>}
                {carpeta.creadaEn && <> · Creada el {formatearFechaHora(carpeta.creadaEn)}</>}
              </p>
            ) : (
              <p className="small text-muted mb-2">Proceso anterior a las carpetas por postulación.</p>
            )}
            <p className="small text-muted mb-2">
              Solo el personal autorizado puede ver estos archivos. No son públicos ni se envían por correo.
            </p>
            {(carpeta.archivos ?? []).length === 0 ? (
              <p className="text-muted small mb-0">Todavía no hay archivos.</p>
            ) : (
              <ul className="list-group list-group-flush mb-2">
                {(carpeta.archivos ?? []).map((archivo) => (
                  <li key={archivo.tipo} className="list-group-item d-flex justify-content-between align-items-center px-0">
                    <span>
                      <strong className="d-block small">{archivo.etiqueta}</strong>
                      <span className="small text-muted">{archivo.nombre}</span>
                    </span>
                    <button type="button" className="btn btn-sm btn-outline-secondary" onClick={() => bajar(archivo)}
                      aria-label={`Descargar ${archivo.etiqueta}`}>
                      <i className="bi bi-download" aria-hidden="true"></i>
                    </button>
                  </li>
                ))}
              </ul>
            )}
          </>
        )}

        {puedeSubirAnotaciones && (
          <div className="border-top pt-2">
            <div className="form-check small">
              <input className="form-check-input" type="checkbox" id="anotacionesAutorizadas" checked={autorizado}
                onChange={(e) => setAutorizado(e.target.checked)} />
              <label className="form-check-label" htmlFor="anotacionesAutorizadas">
                El candidato autorizó registrar o transcribir la entrevista
              </label>
            </div>
            <input ref={input} type="file" className="d-none" accept=".pdf,.doc,.docx,.txt" onChange={subir}
              data-testid="input-anotaciones" />
            <button type="button" className="btn btn-sm btn-outline-primary mt-2" disabled={!autorizado || subiendo}
              title={!autorizado ? 'Primero confirma la autorización del candidato' : undefined}
              onClick={() => input.current?.click()}>
              {subiendo ? 'Subiendo...' : 'Subir anotaciones o transcripción'}
            </button>
          </div>
        )}
        {aviso && <div className={`alert alert-${aviso.tipo} py-2 mt-2 mb-0 small`} role="status">{aviso.texto}</div>}
      </div>
    </section>
  );
}

export default CarpetaPrivada;
