import { formatearHora } from '../utils/fechas';

// Aviso del límite diario de la IA (plan gratuito de Groq). uso: el campo "uso" de GET /ia/estado.
// NORMAL no muestra nada; ALTO avisa que queda poco; AGOTADO dice desde qué hora vuelve a estar disponible.
function AvisoUsoIa({ uso, className = '' }) {
  if (!uso || uso.nivel === 'NORMAL') return null;
  if (uso.nivel === 'AGOTADO') {
    const hora = formatearHora(uso.disponibleDesde);
    return (
      <div className={`alert alert-danger py-2 small ${className}`} role="status">
        <i className="bi bi-hourglass-split" aria-hidden="true"></i>{' '}
        Se agotó el uso gratuito de IA por hoy.
        {hora ? ` Vuelve a estar disponible cerca de las ${hora}.` : ' Vuelve a estar disponible más tarde.'}
      </div>
    );
  }
  return (
    <div className={`alert alert-warning py-2 small ${className}`} role="status">
      <i className="bi bi-exclamation-triangle" aria-hidden="true"></i>{' '}
      Queda poco uso de IA por hoy (se ha usado cerca del {uso.porcentaje}% del límite diario gratuito).
      Úsala para lo más importante.
    </div>
  );
}

export default AvisoUsoIa;
