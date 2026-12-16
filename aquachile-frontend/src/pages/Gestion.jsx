import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { ApiError } from '../services/api';
import { ESTADOS_UI, ESTADOS_POSTULACION_UI } from '../data/catalogos';
import { formatearFecha } from '../utils/fechas';
import './Gestion.css';

const MESES = ['ene', 'feb', 'mar', 'abr', 'may', 'jun', 'jul', 'ago', 'sep', 'oct', 'nov', 'dic'];

function Indicador({ valor, etiqueta, destacado }) {
  return (
    <div className={`gestion-indicador ${destacado ? 'destacado' : ''}`}>
      <div className="gestion-indicador-valor">{valor ?? '—'}</div>
      <div className="gestion-indicador-etiqueta">{etiqueta}</div>
    </div>
  );
}

// Barras horizontales: cada fila con su etiqueta, la barra y el número a la derecha.
function Barras({ titulo, datos, colores = {} }) {
  const maximo = Math.max(1, ...datos.map((d) => d.valor));
  return (
    <section className="gestion-panel" aria-label={titulo}>
      <h3>{titulo}</h3>
      {datos.map((d) => (
        <div key={d.clave} className="gestion-barra-fila">
          <span className="gestion-barra-etiqueta">{d.etiqueta}</span>
          <span className="gestion-barra-pista">
            <span className="gestion-barra" style={{ width: `${(d.valor / maximo) * 100}%`, backgroundColor: colores[d.clave] ?? '#4b6a85' }} />
          </span>
          <span className="gestion-barra-valor">{d.valor}</span>
        </div>
      ))}
    </section>
  );
}

// Panel de jefatura: indicadores de datos reales, carga por evaluador y casos atrasados. Solo lectura.
function Gestion() {
  const { api } = useAuth();
  const [filtros, setFiltros] = useState({ evaluadorId: '', desde: '', hasta: '' });
  const [datos, setDatos] = useState(null);
  const [evaluadores, setEvaluadores] = useState([]);
  const [error, setError] = useState('');

  useEffect(() => {
    let cancelado = false;
    const parametros = new URLSearchParams(Object.entries(filtros).filter(([, v]) => v));
    api(`/gestion${parametros.toString() ? `?${parametros}` : ''}`)
      .then((respuesta) => {
        if (cancelado) return;
        setDatos(respuesta);
        setError('');
        // La lista de evaluadores se toma de la primera respuesta sin filtro
        if (!filtros.evaluadorId) setEvaluadores(respuesta.porEvaluador.map((e) => ({ id: e.evaluadorId, nombre: e.nombre })));
      })
      .catch((e) => {
        if (!cancelado) setError(e instanceof ApiError ? e.message : 'No se pudieron cargar los indicadores.');
      });
    return () => {
      cancelado = true;
    };
  }, [api, filtros]);

  const cambiar = (campo) => (e) => setFiltros((prev) => ({ ...prev, [campo]: e.target.value }));
  const t = datos?.totales;
  const maxMes = Math.max(1, ...(datos?.porMes ?? []).flatMap((m) => [m.creadas, m.finalizadas]));

  return (
    <div className="container py-4 text-start">
      <h2 className="fw-bold" style={{ color: '#445664' }}>Panel de gestión</h2>
      <p className="text-muted">
        Indicadores calculados con los datos del sistema. Vista de consulta: desde aquí no se modifican evaluaciones.
      </p>

      <form className="row g-2 mb-3" onSubmit={(e) => e.preventDefault()} aria-label="Filtros">
        <div className="col-sm-4">
          <label htmlFor="gestionEvaluador" className="form-label small mb-1">Evaluador</label>
          <select id="gestionEvaluador" className="form-select form-select-sm" value={filtros.evaluadorId} onChange={cambiar('evaluadorId')}>
            <option value="">Todos</option>
            {evaluadores.map((e) => <option key={e.id} value={e.id}>{e.nombre}</option>)}
          </select>
        </div>
        <div className="col-sm-3">
          <label htmlFor="gestionDesde" className="form-label small mb-1">Desde</label>
          <input id="gestionDesde" type="date" className="form-control form-control-sm" value={filtros.desde} onChange={cambiar('desde')} />
        </div>
        <div className="col-sm-3">
          <label htmlFor="gestionHasta" className="form-label small mb-1">Hasta</label>
          <input id="gestionHasta" type="date" className="form-control form-control-sm" value={filtros.hasta} onChange={cambiar('hasta')} />
        </div>
        <div className="col-sm-2 d-flex align-items-end">
          <button type="button" className="btn btn-sm btn-outline-secondary w-100" onClick={() => setFiltros({ evaluadorId: '', desde: '', hasta: '' })}>
            Limpiar
          </button>
        </div>
      </form>

      {error && <div className="alert alert-danger py-2">{error}</div>}
      {!datos && !error && <p className="text-muted">Cargando indicadores...</p>}

      {datos && (
        <>
          <div className="gestion-indicadores">
            <Indicador valor={t.postulaciones} etiqueta="Postulaciones" />
            <Indicador valor={t.pendientes} etiqueta="Solicitudes pendientes" />
            <Indicador valor={t.entrevistasAgendadas} etiqueta="Entrevistas agendadas" />
            <Indicador valor={t.enProceso} etiqueta="Procesos en curso" />
            <Indicador valor={t.finalizadas} etiqueta="Evaluaciones finalizadas" />
            <Indicador valor={t.atrasadas} etiqueta={`Atrasadas (más de ${datos.plazoDias} días)`} destacado={t.atrasadas > 0} />
            <Indicador valor={t.promedioDiasCierre != null ? `${t.promedioDiasCierre} d` : null} etiqueta="Promedio hasta finalizar" />
          </div>

          <div className="row g-3 mt-1">
            <div className="col-lg-6">
              <Barras
                titulo="Solicitudes por estado"
                datos={Object.entries(datos.solicitudesPorEstado).map(([clave, valor]) => ({ clave, valor, etiqueta: ESTADOS_UI[clave]?.etiqueta ?? clave }))}
                colores={Object.fromEntries(Object.entries(ESTADOS_UI).map(([k, v]) => [k, v.text]))}
              />
            </div>
            <div className="col-lg-6">
              <Barras
                titulo="Postulaciones por estado"
                datos={Object.entries(datos.postulacionesPorEstado).map(([clave, valor]) => ({ clave, valor, etiqueta: ESTADOS_POSTULACION_UI[clave]?.etiqueta ?? clave }))}
              />
            </div>
            <div className="col-lg-6">
              <section className="gestion-panel" aria-label="Tendencia de los últimos 6 meses">
                <h3>Últimos 6 meses</h3>
                <div className="gestion-columnas">
                  {datos.porMes.map((m) => {
                    const [anio, mes] = m.mes.split('-');
                    return (
                      <div key={m.mes} className="gestion-mes">
                        <div className="gestion-mes-barras">
                          <span className="creadas" style={{ height: `${(m.creadas / maxMes) * 100}%` }} title={`${m.creadas} creadas`} />
                          <span className="finalizadas" style={{ height: `${(m.finalizadas / maxMes) * 100}%` }} title={`${m.finalizadas} finalizadas`} />
                        </div>
                        <div className="small">{MESES[Number(mes) - 1]} {anio.slice(2)}</div>
                        <div className="small text-muted">{m.creadas} / {m.finalizadas}</div>
                      </div>
                    );
                  })}
                </div>
                <p className="small text-muted mb-0 mt-2">
                  <span className="gestion-leyenda creadas" /> Creadas · <span className="gestion-leyenda finalizadas" /> Finalizadas
                </p>
              </section>
            </div>
            <div className="col-lg-6">
              <Barras
                titulo="Resultado general de las evaluaciones"
                datos={Object.entries(datos.resultados).map(([clave, valor]) => ({ clave, valor, etiqueta: clave }))}
              />
            </div>
          </div>

          <section className="gestion-panel mt-3" aria-label="Carga por evaluador">
            <h3>Carga de trabajo por evaluador</h3>
            <div className="table-responsive">
              <table className="table table-sm align-middle mb-0">
                <thead>
                  <tr>
                    <th>Evaluador</th><th>Abiertas</th><th>Pendientes</th><th>En proceso</th><th>En pausa</th>
                    <th>Entrevistas agendadas</th><th>Finalizadas</th><th>Atrasadas</th>
                  </tr>
                </thead>
                <tbody>
                  {datos.porEvaluador.map((e) => (
                    <tr key={e.evaluadorId}>
                      <td>{e.nombre}</td><td className="fw-semibold">{e.abiertas}</td><td>{e.pendientes}</td><td>{e.enProceso}</td>
                      <td>{e.enPausa}</td><td>{e.entrevistasAgendadas}</td><td>{e.finalizadas}</td>
                      <td>{e.atrasadas > 0 ? <span className="badge text-bg-danger">{e.atrasadas}</span> : 0}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </section>

          <section className="gestion-panel mt-3" aria-label="Casos atrasados">
            <h3>Casos atrasados</h3>
            {datos.atrasadas.length === 0 ? (
              <p className="text-muted small mb-0">No hay solicitudes atrasadas. Plazo: {datos.plazoDias} días desde la solicitud.</p>
            ) : (
              <div className="table-responsive">
                <table className="table table-sm align-middle mb-0">
                  <thead>
                    <tr><th>Candidato</th><th>Cargo</th><th>Evaluador</th><th>Estado</th><th>Plazo</th><th>Atraso</th></tr>
                  </thead>
                  <tbody>
                    {datos.atrasadas.map((a) => (
                      <tr key={a.solicitudId}>
                        <td><Link to={`/solicitudes/${a.solicitudId}`}>{a.candidato}</Link></td>
                        <td>{a.cargo}</td><td>{a.evaluador ?? 'Sin evaluador'}</td>
                        <td>{ESTADOS_UI[a.estado]?.etiqueta ?? a.estado}</td>
                        <td>{formatearFecha(a.plazo)}</td>
                        <td className="text-danger fw-semibold">{a.diasAtraso} {a.diasAtraso === 1 ? 'día' : 'días'}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>
        </>
      )}
    </div>
  );
}

export default Gestion;
