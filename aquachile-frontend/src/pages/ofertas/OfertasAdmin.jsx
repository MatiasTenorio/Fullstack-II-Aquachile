import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import { ApiError } from '../../services/api';
import { ESTADOS_OFERTA_UI, MODALIDADES_OFERTA, MOTIVOS_CIERRE_OFERTA, ROLES } from '../../data/catalogos';
import { formatearSueldo } from '../../utils/formato';
import { formatearFecha } from '../../utils/fechas';

const COLOR_BOTON = { backgroundColor: '#445664', color: '#FFFFFF' };

// Administración de ofertas: crear, editar, publicar, retirar del portal y eliminar.
function OfertasAdmin() {
  const { api, usuarioActual } = useAuth();
  const esAnalista = usuarioActual?.rol === ROLES.ANALISTA;
  const [ofertas, setOfertas] = useState([]);
  const [cargando, setCargando] = useState(true);
  const [error, setError] = useState('');
  const [aviso, setAviso] = useState(null);
  const [estado, setEstado] = useState('');
  const [busqueda, setBusqueda] = useState('');
  const [ocupadoId, setOcupadoId] = useState(null);

  useEffect(() => {
    let cancelado = false;
    setCargando(true);
    api(`/ofertas${estado ? `?estado=${estado}` : ''}`)
      .then((datos) => {
        if (!cancelado) {
          setOfertas(datos);
          setError('');
        }
      })
      .catch((e) => {
        if (!cancelado) setError(e instanceof ApiError ? e.message : 'No se pudieron cargar las ofertas.');
      })
      .finally(() => {
        if (!cancelado) setCargando(false);
      });
    return () => {
      cancelado = true;
    };
  }, [api, estado]);

  const cambiarPublicacion = async (oferta, publicada) => {
    setAviso(null);
    setOcupadoId(oferta.id);
    try {
      const actualizada = await api(`/ofertas/${oferta.id}/publicacion`, {
        method: 'PATCH',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ publicada }),
      });
      setOfertas((prev) => prev.map((o) => (o.id === actualizada.id ? actualizada : o)));
      setAviso({ tipo: 'success', texto: publicada ? `"${oferta.cargo}" quedó publicada en el portal.` : `"${oferta.cargo}" se retiró del portal.` });
    } catch (e) {
      setAviso({ tipo: 'danger', texto: e instanceof ApiError ? e.message : 'No se pudo cambiar la publicación.' });
    } finally {
      setOcupadoId(null);
    }
  };

  // Cierre por falta de cupos o decisión administrativa (formulario en la misma fila)
  const [cerrando, setCerrando] = useState(null); // { id, motivo, comentario, error }
  const cerrar = async (e, oferta) => {
    e.preventDefault();
    if (!cerrando.motivo) {
      setCerrando((prev) => ({ ...prev, error: 'Elige el motivo del cierre' }));
      return;
    }
    setAviso(null);
    setOcupadoId(oferta.id);
    try {
      const actualizada = await api(`/ofertas/${oferta.id}/cierre`, {
        method: 'PATCH',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ motivo: cerrando.motivo, comentario: cerrando.comentario.trim() || null }),
      });
      setOfertas((prev) => prev.map((o) => (o.id === actualizada.id ? actualizada : o)));
      setCerrando(null);
      setAviso({ tipo: 'success', texto: `"${oferta.cargo}" quedó cerrada y ya no recibe postulaciones.` });
    } catch (err) {
      setAviso({ tipo: 'danger', texto: err instanceof ApiError ? err.message : 'No se pudo cerrar la oferta.' });
    } finally {
      setOcupadoId(null);
    }
  };

  const eliminar = async (oferta) => {
    if (!window.confirm(`¿Eliminar la oferta "${oferta.cargo}"? Esta acción no se puede deshacer.`)) return;
    setAviso(null);
    setOcupadoId(oferta.id);
    try {
      await api(`/ofertas/${oferta.id}`, { method: 'DELETE' });
      setOfertas((prev) => prev.filter((o) => o.id !== oferta.id));
      setAviso({ tipo: 'success', texto: `Se eliminó la oferta "${oferta.cargo}".` });
    } catch (e) {
      setAviso({ tipo: 'danger', texto: e instanceof ApiError ? e.message : 'No se pudo eliminar la oferta.' });
    } finally {
      setOcupadoId(null);
    }
  };

  const texto = busqueda.trim().toLowerCase();
  const visibles = texto
    ? ofertas.filter((o) => `${o.cargo} ${o.ubicacion} ${o.familiaCargo}`.toLowerCase().includes(texto))
    : ofertas;

  return (
    <div className="container-fluid py-4 px-4 text-start">
      <div className="d-flex justify-content-between align-items-start flex-wrap gap-2">
        <div>
          <h2 className="fw-bold" style={{ color: '#445664' }}>Ofertas laborales</h2>
          <p className="text-muted">Las ofertas publicadas aparecen en el portal público de empleos.</p>
        </div>
        <div className="d-flex gap-2">
          <a href="/empleos" target="_blank" rel="noreferrer" className="btn btn-outline-secondary">
            <i className="bi bi-box-arrow-up-right" aria-hidden="true"></i> Ver portal
          </a>
          <Link to="/ofertas/nueva" className="btn" style={COLOR_BOTON}>
            <i className="bi bi-plus-lg" aria-hidden="true"></i> Nueva oferta
          </Link>
        </div>
      </div>

      <div className="row g-2 mb-3">
        <div className="col-md-8">
          <input className="form-control" placeholder="Buscar por cargo, ubicación o área..." aria-label="Buscar ofertas" value={busqueda} onChange={(e) => setBusqueda(e.target.value)} />
        </div>
        <div className="col-md-4">
          <select className="form-select" aria-label="Filtrar por estado" value={estado} onChange={(e) => setEstado(e.target.value)}>
            <option value="">Todos los estados</option>
            {Object.entries(ESTADOS_OFERTA_UI).map(([valor, ui]) => <option key={valor} value={valor}>{ui.etiqueta}</option>)}
          </select>
        </div>
      </div>

      {aviso && <div className={`alert alert-${aviso.tipo} py-2`} role="alert">{aviso.texto}</div>}
      {error && <div className="alert alert-danger py-2" role="alert">{error}</div>}

      <div className="table-responsive">
        <table className="table align-middle">
          <thead>
            <tr style={{ color: '#445664' }}>
              <th>Cargo</th>
              <th>Ubicación y modalidad</th>
              <th>Sueldo</th>
              <th>Cupos</th>
              <th>Postulaciones</th>
              <th>Estado</th>
              <th className="text-end">Acciones</th>
            </tr>
          </thead>
          <tbody>
            {visibles.map((o) => {
              const ui = ESTADOS_OFERTA_UI[o.estado] ?? { etiqueta: o.estado, bg: '#e9ecef', text: '#495057' };
              const ocupado = ocupadoId === o.id;
              return (
                <tr key={o.id}>
                  <td>
                    <div className="fw-semibold">{o.cargo}</div>
                    <div className="small text-muted">{o.familiaCargo}</div>
                  </td>
                  <td>
                    <div>{o.ubicacion}</div>
                    <div className="small text-muted">{MODALIDADES_OFERTA[o.modalidad] ?? o.modalidad}</div>
                  </td>
                  <td className="text-nowrap">{formatearSueldo(o.sueldoMin, o.sueldoMax)}</td>
                  <td>{o.cupos}</td>
                  <td>
                    {esAnalista && o.postulaciones > 0
                      ? <Link to={`/postulaciones?oferta=${o.id}`}>{o.postulaciones}</Link>
                      : o.postulaciones}
                  </td>
                  <td>
                    <span className="badge rounded-pill px-3 py-2" style={{ backgroundColor: ui.bg, color: ui.text }}>{ui.etiqueta}</span>
                    {o.fechaPublicacion && <div className="small text-muted mt-1">Desde {formatearFecha(o.fechaPublicacion.slice(0, 10))}</div>}
                    {o.fechaCierre && o.estado !== 'CERRADA' && <div className="small text-muted">Hasta {formatearFecha(o.fechaCierre)}</div>}
                    {o.estado === 'CERRADA' && (
                      <div className="small text-muted mt-1">{o.motivoCierreEtiqueta}{o.comentarioCierre && `: ${o.comentarioCierre}`}</div>
                    )}
                  </td>
                  <td className="text-end text-nowrap">
                    {o.estado === 'CERRADA' ? null : <>
                    <Link to={`/ofertas/${o.id}/editar`} className="btn btn-sm btn-outline-secondary me-1">Editar</Link>
                    {o.estado === 'PUBLICADA' ? (
                      <button type="button" className="btn btn-sm btn-outline-secondary me-1" disabled={ocupado} onClick={() => cambiarPublicacion(o, false)}>
                        Retirar
                      </button>
                    ) : (
                      <button type="button" className="btn btn-sm me-1" style={COLOR_BOTON} disabled={ocupado} onClick={() => cambiarPublicacion(o, true)}>
                        Publicar
                      </button>
                    )}
                    {o.estado !== 'BORRADOR' && (
                      <button type="button" className="btn btn-sm btn-outline-dark me-1" disabled={ocupado}
                        onClick={() => setCerrando({ id: o.id, motivo: '', comentario: '', error: '' })}>
                        Cerrar
                      </button>
                    )}
                    </>}
                    {o.postulaciones === 0 && (
                      <button type="button" className="btn btn-sm btn-outline-danger" aria-label={`Eliminar ${o.cargo}`} disabled={ocupado} onClick={() => eliminar(o)}>
                        <i className="bi bi-trash" aria-hidden="true"></i>
                      </button>
                    )}
                    {cerrando?.id === o.id && (
                      <form className="text-start mt-2 p-2 border rounded bg-light" noValidate onSubmit={(e) => cerrar(e, o)} aria-label={`Cerrar ${o.cargo}`}>
                        <label htmlFor={`motivo-${o.id}`} className="form-label small mb-1">Motivo del cierre</label>
                        <select id={`motivo-${o.id}`} className={`form-select form-select-sm ${cerrando.error ? 'is-invalid' : ''}`}
                          value={cerrando.motivo} onChange={(e) => setCerrando((prev) => ({ ...prev, motivo: e.target.value, error: '' }))}>
                          <option value="">Elige un motivo</option>
                          {Object.entries(MOTIVOS_CIERRE_OFERTA).map(([valor, etiqueta]) => <option key={valor} value={valor}>{etiqueta}</option>)}
                        </select>
                        {cerrando.error && <div className="invalid-feedback">{cerrando.error}</div>}
                        <label htmlFor={`comentario-${o.id}`} className="form-label small mb-1 mt-2">Comentario (opcional)</label>
                        <input id={`comentario-${o.id}`} className="form-control form-control-sm" maxLength={300} value={cerrando.comentario}
                          onChange={(e) => setCerrando((prev) => ({ ...prev, comentario: e.target.value }))} />
                        <div className="d-flex gap-2 justify-content-end mt-2">
                          <button type="button" className="btn btn-sm btn-outline-secondary" onClick={() => setCerrando(null)}>Volver</button>
                          <button type="submit" className="btn btn-sm btn-dark" disabled={ocupado}>Cerrar oferta</button>
                        </div>
                      </form>
                    )}
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
        {cargando && <p className="text-center text-muted">Cargando ofertas...</p>}
        {!cargando && !error && visibles.length === 0 && <p className="text-center text-muted">No hay ofertas con esos criterios.</p>}
      </div>
    </div>
  );
}

export default OfertasAdmin;
