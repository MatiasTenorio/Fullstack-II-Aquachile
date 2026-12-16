import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { ApiError } from '../services/api';
import { ESTADOS_UI, RESULTADOS_GENERALES, ROLES } from '../data/catalogos';
import { formatearFecha, formatearFechaHora } from '../utils/fechas';
import './Tablero.css';

// Columnas del tablero en el orden del proceso. Canceladas va aparte (se muestra a pedido).
const COLUMNAS = [
  { estado: 'PENDIENTE', titulo: 'Pendiente' },
  { estado: 'EN_PROCESO', titulo: 'En proceso' },
  { estado: 'EN_PAUSA', titulo: 'En pausa' },
  { estado: 'FINALIZADO', titulo: 'Finalizada' },
];

// Qué hace falta para cada movimiento. Las reglas las valida igual el backend.
function analizarMovimiento(solicitud, destino) {
  const origen = solicitud.estado;
  if (origen === destino) return { tipo: 'nada' };
  if (origen === 'PENDIENTE' && destino === 'EN_PROCESO') {
    return { tipo: 'aviso', texto: 'Una solicitud pasa a "En proceso" al agendar la entrevista.', enlace: 'Agendar entrevista' };
  }
  if (origen === 'EN_PROCESO' && destino === 'FINALIZADO') {
    if (!solicitud.informeDisponible) {
      return { tipo: 'aviso', texto: 'Para finalizar, primero sube el informe psicolaboral.', enlace: 'Subir informe' };
    }
    return { tipo: 'resultado' };
  }
  if ((origen === 'PENDIENTE' || origen === 'EN_PROCESO') && destino === 'EN_PAUSA') return { tipo: 'motivo' };
  if (origen === 'EN_PAUSA' && (destino === 'PENDIENTE' || destino === 'EN_PROCESO')) return { tipo: 'directo' };
  return { tipo: 'aviso', texto: 'Ese cambio de estado no está permitido.' };
}

// Tablero Kanban de solicitudes. El evaluador mueve las suyas (arrastrando o con "Mover a");
// el analista y la jefatura lo consultan.
function Tablero() {
  const { api, usuarioActual } = useAuth();
  const rol = usuarioActual?.rol;
  const esEvaluador = rol === ROLES.EVALUADOR;
  const [solicitudes, setSolicitudes] = useState(null);
  const [error, setError] = useState('');
  const [aviso, setAviso] = useState(null);
  const [evaluador, setEvaluador] = useState('');
  const [busqueda, setBusqueda] = useState('');
  const [verCanceladas, setVerCanceladas] = useState(false);
  const [pendiente, setPendiente] = useState(null); // { solicitud, destino, tipo }
  const [motivo, setMotivo] = useState('');
  const [resultado, setResultado] = useState('');
  const [errorDialogo, setErrorDialogo] = useState('');
  const [guardando, setGuardando] = useState(false);
  const [sobre, setSobre] = useState(null);

  const cargar = useCallback(() => {
    api('/solicitudes')
      .then((lista) => {
        setSolicitudes(lista ?? []);
        setError('');
      })
      .catch((e) => setError(e instanceof ApiError ? e.message : 'No se pudo cargar el tablero.'));
  }, [api]);

  useEffect(() => {
    cargar();
  }, [cargar]);

  const evaluadores = useMemo(() => {
    const nombres = new Map();
    (solicitudes ?? []).forEach((s) => s.responsableId && nombres.set(String(s.responsableId), s.responsableNombre));
    return [...nombres.entries()].sort((a, b) => a[1].localeCompare(b[1]));
  }, [solicitudes]);

  const texto = busqueda.trim().toLowerCase();
  const visibles = (solicitudes ?? []).filter((s) => (!evaluador || String(s.responsableId) === evaluador)
    && (!texto || `${s.candidatoNombre} ${s.cargo}`.toLowerCase().includes(texto)));
  const columnas = verCanceladas ? [...COLUMNAS, { estado: 'CANCELADO', titulo: 'Cancelada' }] : COLUMNAS;

  const mover = (solicitud, destino) => {
    setAviso(null);
    const analisis = analizarMovimiento(solicitud, destino);
    if (analisis.tipo === 'nada') return;
    if (analisis.tipo === 'aviso') {
      setAviso({ tipo: 'warning', texto: analisis.texto, solicitudId: analisis.enlace ? solicitud.id : null, enlace: analisis.enlace });
      return;
    }
    if (analisis.tipo === 'directo') {
      enviar(solicitud, destino, {});
      return;
    }
    setMotivo('');
    setResultado('');
    setErrorDialogo('');
    setPendiente({ solicitud, destino, tipo: analisis.tipo });
  };

  const enviar = async (solicitud, destino, extra) => {
    setGuardando(true);
    try {
      await api(`/solicitudes/${solicitud.id}/estado`, {
        method: 'PATCH',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ estado: destino, ...extra }),
      });
      setPendiente(null);
      setAviso({ tipo: 'success', texto: `Solicitud de ${solicitud.candidatoNombre} actualizada.` });
      cargar();
    } catch (e) {
      const texto = e instanceof ApiError ? e.message : 'No se pudo cambiar el estado.';
      if (pendiente) setErrorDialogo(texto);
      else setAviso({ tipo: 'danger', texto });
    } finally {
      setGuardando(false);
    }
  };

  const confirmar = (e) => {
    e.preventDefault();
    if (pendiente.tipo === 'motivo' && !motivo.trim()) {
      setErrorDialogo('Indica el motivo de la pausa');
      return;
    }
    if (pendiente.tipo === 'resultado' && !resultado) {
      setErrorDialogo('Elige el resultado general de la evaluación');
      return;
    }
    enviar(pendiente.solicitud, pendiente.destino,
      pendiente.tipo === 'motivo' ? { motivo: motivo.trim() } : { resultado });
  };

  const puedeMover = (s) => esEvaluador && s.estado !== 'FINALIZADO' && s.estado !== 'CANCELADO';

  return (
    <div className="container-fluid py-4 text-start">
      <h2 className="fw-bold" style={{ color: '#445664' }}>Tablero de solicitudes</h2>
      <p className="text-muted">
        {esEvaluador
          ? 'Arrastra tus solicitudes entre columnas o usa "Mover a". Cada cambio queda en la bitácora con fecha y responsable.'
          : 'Vista de consulta del avance de cada solicitud. Los cambios de estado los hace el evaluador responsable.'}
      </p>

      <div className="row g-2 mb-3 align-items-end">
        <div className="col-sm-4">
          <label htmlFor="tableroBusqueda" className="form-label small mb-1">Buscar</label>
          <input id="tableroBusqueda" className="form-control form-control-sm" placeholder="Candidato o cargo"
            value={busqueda} onChange={(e) => setBusqueda(e.target.value)} />
        </div>
        {!esEvaluador && (
          <div className="col-sm-4">
            <label htmlFor="tableroEvaluador" className="form-label small mb-1">Evaluador</label>
            <select id="tableroEvaluador" className="form-select form-select-sm" value={evaluador} onChange={(e) => setEvaluador(e.target.value)}>
              <option value="">Todos</option>
              {evaluadores.map(([id, nombre]) => <option key={id} value={id}>{nombre}</option>)}
            </select>
          </div>
        )}
        <div className="col-sm-4">
          <div className="form-check">
            <input id="tableroCanceladas" type="checkbox" className="form-check-input" checked={verCanceladas}
              onChange={(e) => setVerCanceladas(e.target.checked)} />
            <label htmlFor="tableroCanceladas" className="form-check-label small">Mostrar canceladas</label>
          </div>
        </div>
      </div>

      {error && <div className="alert alert-danger py-2">{error}</div>}
      {aviso && (
        <div className={`alert alert-${aviso.tipo} py-2`} role="status">
          {aviso.texto}
          {aviso.solicitudId && <> <Link to={`/solicitudes/${aviso.solicitudId}`}>{aviso.enlace}</Link></>}
        </div>
      )}
      {solicitudes === null && !error && <p className="text-muted">Cargando...</p>}

      {pendiente && (
        <form className="tablero-dialogo" onSubmit={confirmar} aria-label="Confirmar cambio de estado">
          <strong>
            {pendiente.tipo === 'motivo' ? 'Pausar' : 'Finalizar'} la solicitud de {pendiente.solicitud.candidatoNombre}
          </strong>
          {pendiente.tipo === 'motivo' ? (
            <div className="mt-2">
              <label htmlFor="tableroMotivo" className="form-label small mb-1">Motivo de la pausa</label>
              <input id="tableroMotivo" className={`form-control form-control-sm ${errorDialogo ? 'is-invalid' : ''}`}
                maxLength={500} value={motivo} onChange={(e) => setMotivo(e.target.value)} />
            </div>
          ) : (
            <div className="mt-2">
              <label htmlFor="tableroResultado" className="form-label small mb-1">Resultado general</label>
              <select id="tableroResultado" className={`form-select form-select-sm ${errorDialogo ? 'is-invalid' : ''}`}
                value={resultado} onChange={(e) => setResultado(e.target.value)}>
                <option value="">Elige un resultado</option>
                {Object.entries(RESULTADOS_GENERALES).map(([valor, etiqueta]) => <option key={valor} value={valor}>{etiqueta}</option>)}
              </select>
            </div>
          )}
          {errorDialogo && <div className="text-danger small mt-1">{errorDialogo}</div>}
          <div className="d-flex gap-2 justify-content-end mt-2">
            <button type="button" className="btn btn-sm btn-outline-secondary" onClick={() => setPendiente(null)} disabled={guardando}>Cancelar</button>
            <button type="submit" className="btn btn-sm btn-primary" disabled={guardando}>{guardando ? 'Guardando...' : 'Confirmar'}</button>
          </div>
        </form>
      )}

      {solicitudes !== null && (
        <div className="tablero">
          {columnas.map((col) => {
            const tarjetas = visibles.filter((s) => s.estado === col.estado);
            const ui = ESTADOS_UI[col.estado];
            return (
              <section
                key={col.estado}
                className={`tablero-columna ${sobre === col.estado ? 'sobre' : ''}`}
                aria-label={`${col.titulo}: ${tarjetas.length} solicitudes`}
                onDragOver={(e) => { if (esEvaluador) { e.preventDefault(); setSobre(col.estado); } }}
                onDragLeave={() => setSobre(null)}
                onDrop={(e) => {
                  e.preventDefault();
                  setSobre(null);
                  const s = (solicitudes ?? []).find((x) => String(x.id) === e.dataTransfer.getData('text/plain'));
                  if (s) mover(s, col.estado);
                }}
              >
                <header className="tablero-columna-titulo" style={{ borderColor: ui?.text }}>
                  {col.titulo} <span className="badge text-bg-light">{tarjetas.length}</span>
                </header>
                {tarjetas.length === 0 && <p className="small text-muted text-center my-3">Sin solicitudes</p>}
                {tarjetas.map((s) => (
                  <article
                    key={s.id}
                    className="tablero-tarjeta"
                    draggable={puedeMover(s)}
                    onDragStart={(e) => e.dataTransfer.setData('text/plain', String(s.id))}
                  >
                    <Link to={`/solicitudes/${s.id}`} className="fw-semibold d-block">{s.candidatoNombre}</Link>
                    <div className="small text-muted">{s.cargo}</div>
                    <div className="small">{s.responsableNombre ?? 'Sin evaluador'}</div>
                    <div className="small text-muted">Solicitud del {formatearFecha(s.fechaSolicitud)}</div>
                    {s.entrevistaInicio && (
                      <div className="small"><i className="bi bi-calendar-event" aria-hidden="true"></i> {formatearFechaHora(s.entrevistaInicio)}</div>
                    )}
                    <div className="d-flex flex-wrap gap-1 mt-1">
                      {s.atrasada && <span className="badge text-bg-danger">Atrasada (plazo {formatearFecha(s.plazo)})</span>}
                      {s.informeDisponible && <span className="badge text-bg-success">Informe listo</span>}
                    </div>
                    {puedeMover(s) && (
                      <select className="form-select form-select-sm mt-2" aria-label={`Mover la solicitud de ${s.candidatoNombre}`}
                        value="" onChange={(e) => e.target.value && mover(s, e.target.value)}>
                        <option value="">Mover a...</option>
                        {COLUMNAS.filter((c) => c.estado !== s.estado).map((c) => <option key={c.estado} value={c.estado}>{c.titulo}</option>)}
                      </select>
                    )}
                  </article>
                ))}
              </section>
            );
          })}
        </div>
      )}
    </div>
  );
}

export default Tablero;
