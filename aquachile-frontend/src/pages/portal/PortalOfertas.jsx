import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ApiError } from '../../services/api';
import { listarOfertasPublicas } from '../../services/portal';
import { FAMILIAS_CARGO, MODALIDADES_OFERTA } from '../../data/catalogos';
import { formatearSueldo, haceCuanto } from '../../utils/formato';
import fondo from '../../assets/montana-sobre-mar.png';
import { formatearFecha } from '../../utils/fechas';

// Portal público: cualquier persona ve las ofertas publicadas, las busca y las filtra, sin iniciar sesión.
function PortalOfertas() {
  const [busqueda, setBusqueda] = useState('');
  const [busquedaAplicada, setBusquedaAplicada] = useState('');
  const [familia, setFamilia] = useState('');
  const [modalidad, setModalidad] = useState('');
  const [ubicacion, setUbicacion] = useState('');
  const [ubicacionAplicada, setUbicacionAplicada] = useState('');
  const [ofertas, setOfertas] = useState([]);
  const [cargando, setCargando] = useState(true);
  const [error, setError] = useState('');

  // Espera a que la persona deje de escribir antes de consultar.
  useEffect(() => {
    const espera = setTimeout(() => {
      setBusquedaAplicada(busqueda.trim());
      setUbicacionAplicada(ubicacion.trim());
    }, 300);
    return () => clearTimeout(espera);
  }, [busqueda, ubicacion]);

  useEffect(() => {
    let cancelado = false;
    setCargando(true);
    listarOfertasPublicas({ busqueda: busquedaAplicada, familiaCargo: familia, modalidad, ubicacion: ubicacionAplicada })
      .then((datos) => {
        if (cancelado) return;
        setOfertas(datos);
        setError('');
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
  }, [busquedaAplicada, familia, modalidad, ubicacionAplicada]);

  const hayFiltros = busqueda || familia || modalidad || ubicacion;
  const limpiar = () => {
    setBusqueda('');
    setFamilia('');
    setModalidad('');
    setUbicacion('');
  };

  return (
    <>
      <section className="portal-hero" style={{ '--portal-fondo': `url(${fondo})` }}>
        <div className="mx-auto" style={{ maxWidth: '1100px' }}>
          <h1>Trabaja en AquaChile</h1>
          <p>Revisa nuestras oportunidades laborales y postula en línea adjuntando tu CV.</p>
        </div>
      </section>

      <div className="portal-buscador">
        <div className="row g-2">
          <div className="col-md-4">
            <div className="input-group">
              <span className="input-group-text bg-white"><i className="bi bi-search" aria-hidden="true"></i></span>
              <input
                type="search"
                className="form-control"
                placeholder="Cargo, ciudad o palabra clave"
                aria-label="Buscar ofertas"
                value={busqueda}
                onChange={(e) => setBusqueda(e.target.value)}
              />
            </div>
          </div>
          <div className="col-md-2">
            <input
              type="search"
              className="form-control"
              placeholder="Ubicación"
              aria-label="Filtrar por ubicación"
              value={ubicacion}
              onChange={(e) => setUbicacion(e.target.value)}
            />
          </div>
          <div className="col-6 col-md-3">
            <select className="form-select" aria-label="Filtrar por área" value={familia} onChange={(e) => setFamilia(e.target.value)}>
              <option value="">Todas las áreas</option>
              {FAMILIAS_CARGO.map((f) => <option key={f} value={f}>{f}</option>)}
            </select>
          </div>
          <div className="col-6 col-md-3">
            <select className="form-select" aria-label="Filtrar por modalidad" value={modalidad} onChange={(e) => setModalidad(e.target.value)}>
              <option value="">Todas las modalidades</option>
              {Object.entries(MODALIDADES_OFERTA).map(([valor, etiqueta]) => <option key={valor} value={valor}>{etiqueta}</option>)}
            </select>
          </div>
        </div>
      </div>

      <main className="portal-contenido">
        <div className="d-flex justify-content-between align-items-center mb-3">
          <p className="text-muted mb-0" aria-live="polite">
            {cargando ? 'Buscando ofertas...' : `${ofertas.length} ${ofertas.length === 1 ? 'oferta disponible' : 'ofertas disponibles'}`}
          </p>
          {hayFiltros && (
            <button type="button" className="btn btn-sm btn-link" onClick={limpiar}>Limpiar filtros</button>
          )}
        </div>

        {error && <div className="alert alert-danger" role="alert">{error}</div>}

        {!cargando && !error && ofertas.length === 0 && (
          <div className="text-center text-muted py-5">
            <i className="bi bi-briefcase fs-1 d-block mb-2" aria-hidden="true"></i>
            {hayFiltros ? 'No hay ofertas que coincidan con tu búsqueda.' : 'Por ahora no hay ofertas publicadas.'}
          </div>
        )}

        <div className="row g-3">
          {ofertas.map((o) => (
            <div key={o.id} className="col-md-6 col-lg-4">
              <Link to={`/empleos/${o.id}`} className="oferta-tarjeta">
                <span className="oferta-familia">{o.familiaCargo}</span>
                <h2>{o.cargo}</h2>
                <div className="oferta-dato"><i className="bi bi-geo-alt" aria-hidden="true"></i>{o.ubicacion}</div>
                <div className="oferta-dato"><i className="bi bi-building" aria-hidden="true"></i>{MODALIDADES_OFERTA[o.modalidad] ?? o.modalidad}</div>
                <div className="oferta-dato oferta-sueldo"><i className="bi bi-cash" aria-hidden="true"></i>{formatearSueldo(o.sueldoMin, o.sueldoMax)}</div>
                <div className="oferta-dato"><i className="bi bi-people" aria-hidden="true"></i>{o.cupos} {o.cupos === 1 ? 'vacante' : 'vacantes'}</div>
                {o.fechaCierre && (
                  <div className="oferta-dato"><i className="bi bi-calendar-x" aria-hidden="true"></i>Postula hasta el {formatearFecha(o.fechaCierre)}</div>
                )}
                <div className="oferta-pie">
                  <small className="text-muted">{haceCuanto(o.fechaPublicacion)}</small>
                  <span className="small fw-semibold" style={{ color: '#445664' }}>Ver oferta <i className="bi bi-arrow-right" aria-hidden="true"></i></span>
                </div>
              </Link>
            </div>
          ))}
        </div>
      </main>
    </>
  );
}

export default PortalOfertas;
