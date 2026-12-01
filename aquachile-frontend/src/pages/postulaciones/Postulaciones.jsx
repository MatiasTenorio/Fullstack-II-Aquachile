import { useEffect, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import { ApiError } from '../../services/api';
import { ESTADOS_POSTULACION_UI } from '../../data/catalogos';
import { formatearFechaHora } from '../../utils/fechas';

// Postulaciones que llegaron desde el portal; el analista las revisa una por una.
function Postulaciones() {
  const { api } = useAuth();
  const navigate = useNavigate();
  const [parametros] = useSearchParams();
  const [ofertas, setOfertas] = useState([]);
  // Llega con ?oferta=ID desde el listado de ofertas
  const [ofertaId, setOfertaId] = useState(parametros.get('oferta') ?? '');
  const [estado, setEstado] = useState(parametros.get('estado') ?? '');
  const [busqueda, setBusqueda] = useState('');
  const [busquedaAplicada, setBusquedaAplicada] = useState('');
  const [postulaciones, setPostulaciones] = useState([]);
  const [cargando, setCargando] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    api('/ofertas').then(setOfertas).catch(() => {
      // sin la lista solo se pierde el filtro por oferta
    });
  }, [api]);

  useEffect(() => {
    const espera = setTimeout(() => setBusquedaAplicada(busqueda.trim()), 300);
    return () => clearTimeout(espera);
  }, [busqueda]);

  useEffect(() => {
    let cancelado = false;
    const consulta = new URLSearchParams();
    if (ofertaId) consulta.set('ofertaId', ofertaId);
    if (estado) consulta.set('estado', estado);
    if (busquedaAplicada) consulta.set('busqueda', busquedaAplicada);
    const texto = consulta.toString();
    setCargando(true);
    api(`/postulaciones${texto ? `?${texto}` : ''}`)
      .then((datos) => {
        if (!cancelado) {
          setPostulaciones(datos);
          setError('');
        }
      })
      .catch((e) => {
        if (!cancelado) setError(e instanceof ApiError ? e.message : 'No se pudieron cargar las postulaciones.');
      })
      .finally(() => {
        if (!cancelado) setCargando(false);
      });
    return () => {
      cancelado = true;
    };
  }, [api, ofertaId, estado, busquedaAplicada]);

  return (
    <div className="container-fluid py-4 px-4 text-start">
      <h2 className="fw-bold" style={{ color: '#445664' }}>Postulaciones</h2>
      <p className="text-muted">Postulaciones recibidas desde el portal de empleos. Revisa cada una para crear su solicitud de evaluación o descartarla.</p>

      <div className="row g-2 mb-3">
        <div className="col-md-4">
          <input className="form-control" placeholder="Buscar por nombre o correo..." aria-label="Buscar postulaciones" value={busqueda} onChange={(e) => setBusqueda(e.target.value)} />
        </div>
        <div className="col-md-5">
          <select className="form-select" aria-label="Filtrar por oferta" value={ofertaId} onChange={(e) => setOfertaId(e.target.value)}>
            <option value="">Todas las ofertas</option>
            {ofertas.map((o) => <option key={o.id} value={o.id}>{o.cargo} · {o.ubicacion}</option>)}
          </select>
        </div>
        <div className="col-md-3">
          <select className="form-select" aria-label="Filtrar por estado" value={estado} onChange={(e) => setEstado(e.target.value)}>
            <option value="">Todos los estados</option>
            {Object.entries(ESTADOS_POSTULACION_UI).map(([valor, ui]) => <option key={valor} value={valor}>{ui.etiqueta}</option>)}
          </select>
        </div>
      </div>

      {error && <div className="alert alert-danger py-2" role="alert">{error}</div>}

      <div className="table-responsive">
        <table className="table align-middle">
          <thead>
            <tr style={{ color: '#445664' }}>
              <th>Postulante</th>
              <th>Oferta</th>
              <th>Recibida</th>
              <th>Estado</th>
            </tr>
          </thead>
          <tbody>
            {postulaciones.map((p) => {
              const ui = ESTADOS_POSTULACION_UI[p.estado] ?? { etiqueta: p.estado, bg: '#e9ecef', text: '#495057' };
              return (
                <tr key={p.id} onClick={() => navigate(`/postulaciones/${p.id}`)} style={{ cursor: 'pointer' }}>
                  <td>
                    <div className="fw-semibold">{p.candidatoNombre}</div>
                    <div className="small text-muted">{p.candidatoCorreo}</div>
                  </td>
                  <td>{p.ofertaCargo}</td>
                  <td>{formatearFechaHora(p.creadaEn)}</td>
                  <td><span className="badge rounded-pill px-3 py-2" style={{ backgroundColor: ui.bg, color: ui.text }}>{ui.etiqueta}</span></td>
                </tr>
              );
            })}
          </tbody>
        </table>
        {cargando && <p className="text-center text-muted">Cargando postulaciones...</p>}
        {!cargando && !error && postulaciones.length === 0 && <p className="text-center text-muted">No hay postulaciones con esos criterios.</p>}
      </div>
    </div>
  );
}

export default Postulaciones;
