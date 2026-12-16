import { useEffect, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import { ApiError } from '../services/api';
import { formatearFechaHora } from '../utils/fechas';

const ESTADOS = {
  ENVIADO: { etiqueta: 'Enviado', clase: 'text-bg-success' },
  ERROR: { etiqueta: 'Error', clase: 'text-bg-danger' },
  OMITIDO: { etiqueta: 'Omitido', clase: 'text-bg-secondary' },
};

// Registro de correos (Resend): qué evento los generó, a quién iban, a quién se entregaron y el resultado.
function CorreosEnviados() {
  const { api } = useAuth();
  const [correos, setCorreos] = useState(null);
  const [error, setError] = useState('');
  const [filtro, setFiltro] = useState('');

  useEffect(() => {
    let cancelado = false;
    api('/correos')
      .then((lista) => {
        if (!cancelado) setCorreos(lista);
      })
      .catch((e) => {
        if (!cancelado) setError(e instanceof ApiError ? e.message : 'No se pudo cargar el registro de correos.');
      });
    return () => {
      cancelado = true;
    };
  }, [api]);

  const visibles = (correos ?? []).filter((c) => !filtro || c.estado === filtro);
  const redirigidos = (correos ?? []).some((c) => c.entregadoA && c.entregadoA !== c.destinatario);

  return (
    <div className="container py-4 text-start">
      <h2 className="fw-bold" style={{ color: '#445664' }}>Correos enviados</h2>
      <p className="text-muted">
        Cada aviso que envía el sistema por Resend queda registrado con su resultado. Los CV nunca se adjuntan.
      </p>
      {redirigidos && (
        <div className="alert alert-info py-2 small">
          Modo demostración activo: los correos se entregan a la cuenta de Resend e indican a quién iban dirigidos.
        </div>
      )}
      {error && <div className="alert alert-danger py-2">{error}</div>}
      <div className="mb-3" style={{ maxWidth: 240 }}>
        <label htmlFor="filtroEstado" className="form-label small mb-1">Resultado</label>
        <select id="filtroEstado" className="form-select form-select-sm" value={filtro} onChange={(e) => setFiltro(e.target.value)}>
          <option value="">Todos</option>
          {Object.entries(ESTADOS).map(([valor, { etiqueta }]) => <option key={valor} value={valor}>{etiqueta}</option>)}
        </select>
      </div>
      {correos === null && !error && <p className="text-muted">Cargando...</p>}
      {correos !== null && visibles.length === 0 && <p className="text-muted">No hay correos registrados.</p>}
      {visibles.length > 0 && (
        <div className="table-responsive">
          <table className="table table-sm align-middle">
            <thead>
              <tr><th>Fecha</th><th>Evento</th><th>Destinatario</th><th>Asunto</th><th>Resultado</th></tr>
            </thead>
            <tbody>
              {visibles.map((c) => (
                <tr key={c.id}>
                  <td className="text-nowrap small">{formatearFechaHora(c.enviadoEn)}</td>
                  <td className="small">{c.tipoEtiqueta}</td>
                  <td className="small">
                    {c.destinatario}
                    {c.entregadoA && c.entregadoA !== c.destinatario && (
                      <div className="text-muted">entregado a {c.entregadoA}</div>
                    )}
                  </td>
                  <td className="small">{c.asunto}</td>
                  <td>
                    <span className={`badge ${ESTADOS[c.estado]?.clase ?? 'text-bg-light'}`}>{ESTADOS[c.estado]?.etiqueta ?? c.estado}</span>
                    {c.detalle && <div className="small text-muted">{c.detalle}</div>}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}

export default CorreosEnviados;
