import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ApiError } from '../../services/api';
import { obtenerOfertaPublica } from '../../services/portal';
import { MODALIDADES_OFERTA } from '../../data/catalogos';
import { formatearFecha } from '../../utils/fechas';
import { formatearSueldo, lineas } from '../../utils/formato';

function Lista({ titulo, texto }) {
  return (
    <>
      <h2>{titulo}</h2>
      <ul>
        {lineas(texto).map((linea, i) => <li key={i}>{linea}</li>)}
      </ul>
    </>
  );
}

// Detalle público de una oferta con todos sus antecedentes y el botón para postular.
function DetalleOferta() {
  const { id } = useParams();
  const [oferta, setOferta] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    let cancelado = false;
    setOferta(null);
    setError('');
    obtenerOfertaPublica(id)
      .then((datos) => {
        if (!cancelado) setOferta(datos);
      })
      .catch((e) => {
        if (!cancelado) setError(e instanceof ApiError ? e.message : 'No se pudo cargar la oferta.');
      });
    return () => {
      cancelado = true;
    };
  }, [id]);

  if (error) {
    return (
      <main className="portal-contenido pt-4">
        <div className="alert alert-warning" role="alert">{error}</div>
        <Link to="/empleos">Ver todas las ofertas</Link>
      </main>
    );
  }
  if (!oferta) {
    return <main className="portal-contenido pt-4"><p className="text-muted">Cargando oferta...</p></main>;
  }

  // La fecha de publicación es un instante; se muestra solo el día.
  const publicada = oferta.fechaPublicacion ? formatearFecha(oferta.fechaPublicacion.slice(0, 10)) : '';

  return (
    <main className="portal-contenido pt-4">
      <Link to="/empleos" className="d-inline-block mb-3"><i className="bi bi-arrow-left" aria-hidden="true"></i> Volver a las ofertas</Link>

      <div className="row g-4">
        <div className="col-lg-8">
          <article className="oferta-detalle">
            <span className="oferta-familia">{oferta.familiaCargo}</span>
            <h1 className="mt-2 mb-1 fw-bold" style={{ color: '#1b2f4b', fontSize: '1.9rem' }}>{oferta.cargo}</h1>
            <p className="text-muted mb-0">
              <i className="bi bi-geo-alt" aria-hidden="true"></i> {oferta.ubicacion} · {MODALIDADES_OFERTA[oferta.modalidad] ?? oferta.modalidad}
            </p>

            <h2>Descripción</h2>
            <p className="mb-0" style={{ whiteSpace: 'pre-line' }}>{oferta.descripcion}</p>
            <Lista titulo="Funciones principales" texto={oferta.funciones} />
            <Lista titulo="Requisitos" texto={oferta.requisitos} />
            <Lista titulo="Beneficios" texto={oferta.beneficios} />
          </article>
        </div>

        <div className="col-lg-4">
          <aside className="oferta-resumen">
            <dl className="mb-3">
              <dt>Sueldo bruto mensual</dt>
              <dd>{formatearSueldo(oferta.sueldoMin, oferta.sueldoMax)}</dd>
              <dt>Modalidad</dt>
              <dd>{MODALIDADES_OFERTA[oferta.modalidad] ?? oferta.modalidad}</dd>
              <dt>Ubicación</dt>
              <dd>{oferta.ubicacion}</dd>
              <dt>Vacantes</dt>
              <dd>{oferta.cupos}</dd>
              {oferta.fechaCierre && (
                <>
                  <dt>Postulaciones hasta</dt>
                  <dd>{formatearFecha(oferta.fechaCierre)}</dd>
                </>
              )}
              {publicada && (
                <>
                  <dt>Fecha de publicación</dt>
                  <dd>{publicada}</dd>
                </>
              )}
            </dl>
            <Link to={`/empleos/${oferta.id}/postular`} className="btn btn-postular w-100">
              Postular a esta oferta
            </Link>
          </aside>
        </div>
      </div>
    </main>
  );
}

export default DetalleOferta;
