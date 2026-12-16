import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import { ApiError, guardarArchivo } from '../../services/api';
import { ESTADOS_POSTULACION_UI, ESTADOS_UI, MODALIDADES_OFERTA } from '../../data/catalogos';
import { formatearFechaHora } from '../../utils/fechas';
import { formatearSueldo } from '../../utils/formato';
import CarpetaPrivada from '../../components/CarpetaPrivada';
import CvPreview from '../../components/CvPreview';
import MotivoForm from '../../components/MotivoForm';
import AnalisisIa from '../../components/AnalisisIa';
import '../DetalleSolicitud.css';

const COLOR_BOTON = { backgroundColor: '#445664', color: '#FFFFFF' };

// Detalle de una postulación: datos del postulante, la oferta y su CV. El analista decide si crea la
// solicitud de evaluación (eligiendo al evaluador) o la descarta con un motivo.
function DetallePostulacion() {
  const { id } = useParams();
  const navigate = useNavigate();
  const { api, descargar } = useAuth();
  const [postulacion, setPostulacion] = useState(null);
  const [errorCarga, setErrorCarga] = useState('');
  const [evaluadores, setEvaluadores] = useState([]);
  const [evaluador, setEvaluador] = useState('');
  const [accion, setAccion] = useState(null); // 'descartar' | null
  const [guardando, setGuardando] = useState(false);
  const [aviso, setAviso] = useState(null);
  const [cv, setCv] = useState(null);
  const [errorCv, setErrorCv] = useState('');

  useEffect(() => {
    let cancelado = false;
    api(`/postulaciones/${id}`)
      .then((datos) => {
        if (!cancelado) setPostulacion(datos);
      })
      .catch((e) => {
        if (!cancelado) setErrorCarga(e instanceof ApiError ? e.message : 'No se pudo cargar la postulación.');
      });
    api('/usuarios/evaluadores')
      .then((lista) => {
        if (!cancelado && Array.isArray(lista)) setEvaluadores(lista);
      })
      .catch(() => {
        // sin la lista no se puede crear la solicitud desde aquí; el resto funciona
      });
    return () => {
      cancelado = true;
    };
  }, [api, id]);

  // El CV está protegido con token: se baja con fetch y se muestra desde una URL local.
  useEffect(() => {
    let cancelado = false;
    let url = null;
    descargar(`/postulaciones/${id}/cv`)
      .then(({ blob, nombre }) => {
        if (cancelado) return;
        url = URL.createObjectURL(blob);
        setCv({ blob, nombre, url });
      })
      .catch((e) => {
        if (!cancelado) setErrorCv(e instanceof ApiError ? e.message : 'No se pudo cargar el CV.');
      });
    return () => {
      cancelado = true;
      if (url) URL.revokeObjectURL(url);
    };
  }, [descargar, id]);

  if (errorCarga) {
    return (
      <div className="container py-4">
        <div className="alert alert-warning">{errorCarga}</div>
        <Link to="/postulaciones">Volver a las postulaciones</Link>
      </div>
    );
  }
  if (!postulacion) return <div className="container py-4"><p className="text-muted">Cargando postulación...</p></div>;

  const { candidato, oferta } = postulacion;
  const ui = ESTADOS_POSTULACION_UI[postulacion.estado] ?? { etiqueta: postulacion.estado, bg: '#e9ecef', text: '#495057' };
  const recibida = postulacion.estado === 'RECIBIDA';

  const ejecutar = async (llamada, exito) => {
    setAviso(null);
    setGuardando(true);
    try {
      const respuesta = await llamada();
      setAccion(null);
      if (exito) setAviso({ tipo: 'success', texto: exito });
      return respuesta;
    } catch (e) {
      setAviso({ tipo: 'warning', texto: e instanceof ApiError ? e.message : 'No se pudo completar la acción.' });
      return null;
    } finally {
      setGuardando(false);
    }
  };

  const crearSolicitud = async () => {
    const solicitud = await ejecutar(() => api(`/postulaciones/${id}/solicitud`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ responsableId: Number(evaluador) }),
    }));
    if (solicitud) navigate(`/solicitudes/${solicitud.id}`);
  };

  const descartar = async (motivo) => {
    const actualizada = await ejecutar(() => api(`/postulaciones/${id}/descarte`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ motivo }),
    }), 'Postulación descartada.');
    if (actualizada) setPostulacion(actualizada);
  };

  const reabrir = async () => {
    const actualizada = await ejecutar(() => api(`/postulaciones/${id}/reapertura`, { method: 'POST' }), 'Postulación reabierta.');
    if (actualizada) setPostulacion(actualizada);
  };

  return (
    <div className="detalle-pagina container-fluid py-3 px-4">
      <div className="row g-3">
        <div className="col-lg-6">
          <section className="panel">
            <header className="panel-encabezado">
              <div className="position-relative d-flex align-items-center justify-content-center py-1">
                <button className="btn btn-sm position-absolute start-0" style={COLOR_BOTON} onClick={() => navigate('/postulaciones')}>Volver</button>
                <h2 className="m-0 fw-bold" style={{ color: '#1b2f4b' }}>Postulación #{postulacion.id}</h2>
              </div>
            </header>

            <div className="panel-cuerpo">
              <div className="candidato">
                <div className="avatar">{candidato.nombre.split(' ').slice(0, 2).map((p) => p[0]).join('').toUpperCase()}</div>
                <div>
                  <strong>{candidato.nombre}</strong>
                  <div className="candidato-email">{candidato.correo} · {candidato.telefono ?? 'Sin teléfono'}</div>
                </div>
              </div>

              <ul className="datos-solicitud">
                <li>Oferta: {oferta.cargo} ({oferta.familiaCargo})</li>
                <li>Ubicación: {oferta.ubicacion} · {MODALIDADES_OFERTA[oferta.modalidad] ?? oferta.modalidad}</li>
                <li>Sueldo: {formatearSueldo(oferta.sueldoMin, oferta.sueldoMax)}</li>
                <li>Recibida: {formatearFechaHora(postulacion.creadaEn)}</li>
                {postulacion.postulacionesDelCandidato > 1 && (
                  <li className="aviso-repetido">Esta persona tiene <strong>{postulacion.postulacionesDelCandidato}</strong> postulaciones</li>
                )}
              </ul>

              {postulacion.estado === 'DESCARTADA' && (
                <div className="aviso-estado" style={{ backgroundColor: ui.bg, color: ui.text }}>
                  <strong>Postulación descartada.</strong>
                  {postulacion.motivoDescarte && <div>Motivo: {postulacion.motivoDescarte}</div>}
                </div>
              )}

              {postulacion.solicitudId && (
                <div className="aviso-estado" style={{ backgroundColor: '#fff3cd', color: '#664d03' }}>
                  Tiene la solicitud de evaluación <strong>#{postulacion.solicitudId}</strong>
                  {postulacion.solicitudEstado && <> ({ESTADOS_UI[postulacion.solicitudEstado]?.etiqueta ?? postulacion.solicitudEstado})</>}.{' '}
                  <Link to={`/solicitudes/${postulacion.solicitudId}`}>Ver solicitud</Link>
                </div>
              )}

              {recibida && accion !== 'descartar' && (
                <div className="seccion">
                  <h3 className="seccion-titulo">Crear solicitud de evaluación</h3>
                  <p className="small text-muted mb-2">Se usarán el cargo de la oferta y el CV de la postulación.</p>
                  <div className="d-flex align-items-end gap-2">
                    <div className="flex-grow-1">
                      <label htmlFor="evaluador" className="form-label small mb-1">Evaluador responsable</label>
                      <select id="evaluador" className="form-select form-select-sm" value={evaluador} onChange={(e) => setEvaluador(e.target.value)}>
                        <option value="">Seleccione un evaluador</option>
                        {evaluadores.map((u) => <option key={u.id} value={u.id}>{u.nombre}</option>)}
                      </select>
                    </div>
                    <button type="button" className="btn btn-sm" style={COLOR_BOTON} disabled={!evaluador || guardando} onClick={crearSolicitud}>
                      {guardando ? 'Creando...' : 'Crear solicitud'}
                    </button>
                  </div>
                </div>
              )}

              {accion === 'descartar' && (
                <MotivoForm
                  titulo="Descartar postulación"
                  descripcion="La postulación queda descartada; puedes reabrirla más adelante."
                  etiquetaBoton="Descartar postulación"
                  peligro
                  enviando={guardando}
                  onConfirmar={descartar}
                  onCancelar={() => setAccion(null)}
                />
              )}

              <div className="seccion">
                <h3 className="seccion-titulo">Análisis del CV con IA</h3>
                <AnalisisIa rutaBase={`/postulaciones/${id}`} cv={cv} />
              </div>
            </div>

            {aviso && <div className={`alert alert-${aviso.tipo} py-2 mx-3 mt-2 mb-0`} role="alert">{aviso.texto}</div>}

            <footer className="panel-acciones">
              <span className="badge rounded-pill px-3 py-2" style={{ backgroundColor: ui.bg, color: ui.text }}>{ui.etiqueta}</span>
              {recibida && accion !== 'descartar' && (
                <button type="button" className="btn btn-sm btn-outline-danger" disabled={guardando} onClick={() => { setAviso(null); setAccion('descartar'); }}>
                  Descartar
                </button>
              )}
              {postulacion.estado === 'DESCARTADA' && (
                <button type="button" className="btn btn-sm btn-outline-secondary" disabled={guardando} onClick={reabrir}>Reabrir</button>
              )}
              <button type="button" className="btn btn-sm" style={COLOR_BOTON} disabled={!cv} onClick={() => guardarArchivo(cv.blob, cv.nombre)}>
                Descargar CV
              </button>
            </footer>
          </section>
        </div>

        <div className="col-lg-6">
          <section className="panel">
            <header className="panel-encabezado"><h2>Previsualización del CV</h2></header>
            <div className="panel-cuerpo panel-visor">
              {!cv && !errorCv && <p className="text-muted p-3">Cargando CV...</p>}
              {errorCv && <div className="alert alert-danger py-2 m-3">{errorCv}</div>}
              {cv && <CvPreview url={cv.url} nombreArchivo={cv.nombre} />}
            </div>
          </section>
          <CarpetaPrivada ruta={`/postulaciones/${id}`} recargar={postulacion.estado} />
        </div>
      </div>
    </div>
  );
}

export default DetallePostulacion;
