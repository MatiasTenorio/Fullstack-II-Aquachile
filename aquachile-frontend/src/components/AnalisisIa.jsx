import { useEffect, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import { ApiError } from '../services/api';
import { NIVELES_IA } from '../data/catalogos';
import { formatearFechaHora } from '../utils/fechas';
import { ErrorTextoCv, extraerTextoCv } from '../utils/textoCv';
import './AnalisisIa.css';

const COLOR_BOTON = { backgroundColor: '#6f42c1', color: '#FFFFFF' };

function Revision({ analisis, onRevisar }) {
  const [conclusion, setConclusion] = useState('');
  const [comentario, setComentario] = useState('');
  const [error, setError] = useState('');
  const [enviando, setEnviando] = useState(false);

  if (analisis.revisado) {
    const deAcuerdo = analisis.conclusion === 'DE_ACUERDO';
    return (
      <div className={`alert ${deAcuerdo ? 'alert-success' : 'alert-secondary'} py-2 mb-0 small`}>
        <strong>Revisado por {analisis.revisadoPor}</strong> el {formatearFechaHora(analisis.revisadoEn)}:{' '}
        {deAcuerdo ? 'de acuerdo con la orientación.' : 'con diferencias.'}
        {analisis.comentario && <div className="mt-1">Comentario: {analisis.comentario}</div>}
      </div>
    );
  }

  const enviar = async (e) => {
    e.preventDefault();
    if (!conclusion) return setError('Indica si estás de acuerdo con el análisis');
    if (conclusion === 'CON_DIFERENCIAS' && !comentario.trim()) return setError('Explica en qué no estás de acuerdo');
    setError('');
    setEnviando(true);
    try {
      await onRevisar({ conclusion, comentario: comentario.trim() || null });
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'No se pudo registrar la revisión.');
      setEnviando(false);
    }
  };

  return (
    <form className="alert alert-warning py-2 mb-0 small" onSubmit={enviar} noValidate>
      <strong>Pendiente de revisión humana.</strong> Revisa el CV y registra tu conclusión: la IA solo orienta.
      <div className="d-flex gap-3 my-2">
        <div className="form-check">
          <input className="form-check-input" type="radio" id="ia-acuerdo" name="conclusion" checked={conclusion === 'DE_ACUERDO'} onChange={() => setConclusion('DE_ACUERDO')} />
          <label className="form-check-label" htmlFor="ia-acuerdo">Estoy de acuerdo</label>
        </div>
        <div className="form-check">
          <input className="form-check-input" type="radio" id="ia-diferencias" name="conclusion" checked={conclusion === 'CON_DIFERENCIAS'} onChange={() => setConclusion('CON_DIFERENCIAS')} />
          <label className="form-check-label" htmlFor="ia-diferencias">Tengo diferencias</label>
        </div>
      </div>
      <label htmlFor="ia-comentario" className="form-label mb-1">
        Comentario {conclusion === 'CON_DIFERENCIAS' ? '(obligatorio)' : '(opcional)'}
      </label>
      <textarea id="ia-comentario" className="form-control form-control-sm mb-2" rows={2} maxLength={500} value={comentario} onChange={(e) => setComentario(e.target.value)} />
      {error && <div className="text-danger mb-2">{error}</div>}
      <button type="submit" className="btn btn-sm btn-dark" disabled={enviando}>{enviando ? 'Guardando...' : 'Registrar revisión'}</button>
    </form>
  );
}

function Resultado({ analisis, onRevisar }) {
  const r = analisis.resultado;
  const nivel = NIVELES_IA[r.nivel] ?? NIVELES_IA.BAJA;
  return (
    <div>
      <div className="d-flex justify-content-between align-items-center flex-wrap gap-2 mb-2">
        <div className="ia-puntaje">
          <strong>{r.puntaje}<small className="fs-6 text-muted">/100</small></strong>
          <span className="badge rounded-pill px-3 py-2" style={{ backgroundColor: nivel.bg, color: nivel.text }}>{nivel.etiqueta}</span>
        </div>
        <span className="small text-muted">Puntaje orientativo, no decide</span>
      </div>

      {r.resumen && <p className="small mb-2">{r.resumen}</p>}

      <table className="table table-sm ia-criterios mb-1">
        <thead>
          <tr>
            <th>Criterio</th>
            <th>Peso</th>
            <th>Puntaje</th>
            <th>Evidencia en el CV</th>
          </tr>
        </thead>
        <tbody>
          {r.criterios.map((c) => (
            <tr key={c.id}>
              <td>
                <div className="fw-semibold">{c.nombre}</div>
                <div className="text-muted" style={{ fontSize: '0.75rem' }}>{c.descripcion}</div>
              </td>
              <td>{c.peso}%</td>
              <td>
                {c.puntaje}
                <div className="ia-barra" aria-hidden="true"><span style={{ width: `${c.puntaje}%` }}></span></div>
              </td>
              <td>{c.evidencia}</td>
            </tr>
          ))}
        </tbody>
      </table>
      <p className="ia-pie mb-3">
        El puntaje total es el promedio ponderado de los criterios, calculado por el sistema (no por la IA).
      </p>

      <div className="row g-3 mb-3">
        <div className="col-md-6">
          <h4 className="h6 fw-bold">Fortalezas</h4>
          <ul className="ia-lista">{r.fortalezas.map((f, i) => <li key={i}>{f}</li>)}</ul>
        </div>
        <div className="col-md-6">
          <h4 className="h6 fw-bold">Brechas o aspectos a confirmar</h4>
          <ul className="ia-lista">{r.brechas.map((b, i) => <li key={i}>{b}</li>)}</ul>
        </div>
      </div>

      {r.preguntas.length > 0 && (
        <div className="mb-3">
          <h4 className="h6 fw-bold">Preguntas sugeridas para la entrevista</h4>
          <ol className="ia-lista">
            {r.preguntas.map((p, i) => (
              <li key={i}>
                {p.pregunta}
                {p.objetivo && <div className="text-muted" style={{ fontSize: '0.75rem' }}>Busca confirmar: {p.objetivo}</div>}
              </li>
            ))}
          </ol>
        </div>
      )}

      <Revision analisis={analisis} onRevisar={onRevisar} />

      <p className="ia-pie mt-2 mb-0">
        Generado por {analisis.generadoPor} el {formatearFechaHora(analisis.generadoEn)} con {analisis.modelo} (Groq).
        Se enviaron {analisis.caracteresEnviados.toLocaleString('es-CL')} caracteres y se ocultaron {analisis.datosOcultados} datos personales.
      </p>
    </div>
  );
}

// Análisis de CV con IA para una postulación o una solicitud. rutaBase: "/postulaciones/4" o "/solicitudes/7".
// cv: { blob, nombre } del CV ya descargado (o null mientras carga).
function AnalisisIa({ rutaBase, cv }) {
  const { api } = useAuth();
  const [estadoIa, setEstadoIa] = useState(null);
  const [analisis, setAnalisis] = useState(null);
  const [paso, setPaso] = useState('inicio'); // inicio | preparando | confirmar | analizando
  const [vistaPrevia, setVistaPrevia] = useState(null); // { textoCv, ...respuesta del backend }
  const [error, setError] = useState('');

  useEffect(() => {
    let cancelado = false;
    api('/ia/estado')
      .then((estado) => {
        if (cancelado) return;
        setEstadoIa(estado);
        if (estado.disponible) {
          api(`${rutaBase}/analisis-ia`).then((ultimo) => {
            if (!cancelado) setAnalisis(ultimo);
          }).catch(() => {
            // si falla, se puede generar uno nuevo igual
          });
        }
      })
      .catch(() => {
        if (!cancelado) setEstadoIa({ disponible: false });
      });
    return () => {
      cancelado = true;
    };
  }, [api, rutaBase]);

  if (!estadoIa) return null;
  if (!estadoIa.disponible) {
    return <p className="small text-muted mb-0">El análisis con IA no está activado en este servidor.</p>;
  }

  const mensaje = (e, porDefecto) => (e instanceof ApiError || e instanceof ErrorTextoCv ? e.message : porDefecto);

  const preparar = async () => {
    setError('');
    setPaso('preparando');
    try {
      const textoCv = await extraerTextoCv(cv.blob, cv.nombre);
      const respuesta = await api(`${rutaBase}/analisis-ia/vista-previa`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ textoCv }),
      });
      setVistaPrevia({ ...respuesta, textoCv });
      setPaso('confirmar');
    } catch (e) {
      setError(mensaje(e, 'No se pudo leer el CV.'));
      setPaso('inicio');
    }
  };

  const enviar = async () => {
    setError('');
    setPaso('analizando');
    try {
      const nuevo = await api(`${rutaBase}/analisis-ia`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ textoCv: vistaPrevia.textoCv }),
      });
      setAnalisis(nuevo);
      setVistaPrevia(null);
      setPaso('inicio');
    } catch (e) {
      setError(mensaje(e, 'No se pudo completar el análisis.'));
      setPaso('confirmar');
    }
  };

  const revisar = async (revision) => {
    const actualizado = await api(`/analisis-ia/${analisis.id}/revision`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(revision),
    });
    setAnalisis(actualizado);
  };

  return (
    <div>
      {error && <div className="alert alert-danger py-2 small" role="alert">{error}</div>}

      {(paso === 'confirmar' || paso === 'analizando') && vistaPrevia && (
        <div className="mb-3">
          <div className="ia-aviso mb-2">
            Se enviará este texto a <strong>{vistaPrevia.proveedor}</strong> ({vistaPrevia.modelo}), un servicio externo de IA.
            Se ocultaron <strong>{vistaPrevia.datosOcultados}</strong> datos personales (nombre, correo, teléfono, RUT y otros).
            {vistaPrevia.recortado && ' El CV es largo: se enviará solo el comienzo.'}
            {' '}Usa solo CVs ficticios o de prueba.
          </div>
          <pre className="ia-texto-enviado" aria-label="Texto que se enviará a la IA">{vistaPrevia.textoEnviado}</pre>
          <div className="d-flex gap-2 justify-content-end">
            <button type="button" className="btn btn-sm btn-outline-secondary" disabled={paso === 'analizando'} onClick={() => { setVistaPrevia(null); setPaso('inicio'); }}>
              Cancelar
            </button>
            <button type="button" className="btn btn-sm" style={COLOR_BOTON} disabled={paso === 'analizando'} onClick={enviar}>
              {paso === 'analizando' ? 'Analizando...' : 'Enviar a la IA'}
            </button>
          </div>
        </div>
      )}

      {analisis && paso !== 'confirmar' && paso !== 'analizando' && <Resultado analisis={analisis} onRevisar={revisar} />}

      {(paso === 'inicio' || paso === 'preparando') && (
        <div className={`d-flex align-items-center gap-2 ${analisis ? 'mt-3' : ''}`}>
          <button type="button" className="btn btn-sm" style={COLOR_BOTON} disabled={!cv || paso === 'preparando'} onClick={preparar}>
            <i className="bi bi-stars" aria-hidden="true"></i>{' '}
            {paso === 'preparando' ? 'Leyendo el CV...' : analisis ? 'Generar un análisis nuevo' : 'Analizar CV con IA'}
          </button>
          {!analisis && <span className="small text-muted">Resumen, criterios y preguntas sugeridas. Antes de enviar verás el texto exacto.</span>}
        </div>
      )}
    </div>
  );
}

export default AnalisisIa;
