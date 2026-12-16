import { useState } from 'react';
import { DURACIONES_ENTREVISTA, ETIQUETA_MODALIDAD, esCorreoCorporativo } from '../data/catalogos';
import { aValorInput } from '../utils/fechas';
import './formularios.css';

// Formulario para agendar una entrevista o reprogramar una existente (si llega "entrevista").
// fechaInicial ("2026-11-19T09:00") deja la fecha ya puesta; la usa el calendario al agendar en un día.
// apilado pone un campo por línea, para cuando el formulario va en un espacio angosto.
// candidato ({ nombre, correo }) se muestra como invitado fijo: Google le envía la invitación.
// onGuardar recibe { inicio, duracionMinutos, modalidad, ubicacion, invitados } listo para enviar al backend.
// Online: Google Calendar genera el enlace de Meet, así que no se pide enlace.
const CORREO = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const MAX_INVITADOS = 5;

function EntrevistaForm({ entrevista, candidato, fechaInicial = '', apilado = false, enviando, onGuardar, onCancelar }) {
  // Ancho de cada campo: en una sola columna si va apilado, o repartidos en dos filas
  const ancho = (clase) => (apilado ? 'col-12' : clase);
  const duracionInicial = entrevista
    ? Math.round((new Date(entrevista.fin) - new Date(entrevista.inicio)) / 60000)
    : 60;
  const [inicio, setInicio] = useState(entrevista ? aValorInput(entrevista.inicio) : fechaInicial);
  const [duracion, setDuracion] = useState(String(duracionInicial));
  const [modalidad, setModalidad] = useState(entrevista?.modalidad ?? 'ONLINE');
  const [ubicacion, setUbicacion] = useState(entrevista?.ubicacion ?? '');
  const [invitados, setInvitados] = useState((entrevista?.invitados ?? []).join(', '));
  const [errores, setErrores] = useState({});

  // Si la entrevista tenía una duración que no está en la lista, se agrega para no perderla
  const duraciones = DURACIONES_ENTREVISTA.includes(duracionInicial)
    ? DURACIONES_ENTREVISTA
    : [...DURACIONES_ENTREVISTA, duracionInicial].sort((a, b) => a - b);

  const handleSubmit = (e) => {
    e.preventDefault();
    const nuevos = {};
    const fecha = new Date(inicio);
    if (!inicio) nuevos.inicio = 'Indica la fecha y hora de la entrevista';
    else if (Number.isNaN(fecha.getTime()) || fecha <= new Date()) nuevos.inicio = 'La entrevista debe agendarse para una fecha y hora futuras';
    if (modalidad === 'PRESENCIAL' && !ubicacion.trim()) nuevos.ubicacion = 'Indica el lugar de la entrevista';
    const lista = invitados.split(/[,;\s]+/).map((c) => c.trim().toLowerCase()).filter(Boolean);
    const invalido = lista.find((c) => !CORREO.test(c));
    if (invalido) nuevos.invitados = `"${invalido}" no es un correo válido`;
    else if (lista.some(esCorreoCorporativo)) nuevos.invitados = 'Las cuentas @aquachile.cl son simuladas y no pueden recibir invitaciones';
    else if (lista.length > MAX_INVITADOS) nuevos.invitados = `Puedes invitar como máximo a ${MAX_INVITADOS} participantes adicionales`;
    setErrores(nuevos);
    if (Object.keys(nuevos).length > 0) return;
    onGuardar({
      inicio: fecha.toISOString(),
      duracionMinutos: Number(duracion),
      modalidad,
      ubicacion: modalidad === 'ONLINE' ? '' : ubicacion.trim(),
      invitados: [...new Set(lista)],
    });
  };

  return (
    <form onSubmit={handleSubmit} noValidate className="formulario-accion">
      <h3 className="seccion-titulo">{entrevista ? 'Reprogramar entrevista' : 'Agendar entrevista'}</h3>
      <div className="row g-2">
        <div className={ancho('col-sm-7')}>
          <label htmlFor="entrevistaInicio" className="form-label small mb-1">Fecha y hora</label>
          <input
            type="datetime-local"
            id="entrevistaInicio"
            className={`form-control form-control-sm ${errores.inicio ? 'is-invalid' : ''}`}
            min={aValorInput(new Date())}
            value={inicio}
            onChange={(e) => setInicio(e.target.value)}
          />
          {errores.inicio && <div className="invalid-feedback">{errores.inicio}</div>}
        </div>
        <div className={ancho('col-sm-5')}>
          <label htmlFor="entrevistaDuracion" className="form-label small mb-1">Duración</label>
          <select
            id="entrevistaDuracion"
            className="form-select form-select-sm"
            value={duracion}
            onChange={(e) => setDuracion(e.target.value)}
          >
            {duraciones.map((minutos) => (
              <option key={minutos} value={minutos}>{minutos} minutos</option>
            ))}
          </select>
        </div>
        <div className={ancho('col-sm-4')}>
          <label htmlFor="entrevistaModalidad" className="form-label small mb-1">Modalidad</label>
          <select
            id="entrevistaModalidad"
            className="form-select form-select-sm"
            value={modalidad}
            onChange={(e) => setModalidad(e.target.value)}
          >
            {Object.entries(ETIQUETA_MODALIDAD).map(([valor, etiqueta]) => (
              <option key={valor} value={valor}>{etiqueta}</option>
            ))}
          </select>
        </div>
        <div className={ancho('col-sm-8')}>
          {modalidad === 'ONLINE' ? (
            <div className="small text-muted pt-sm-4">
              <i className="bi bi-camera-video" aria-hidden="true"></i> Google Calendar generará el enlace de Google Meet.
            </div>
          ) : (
            <>
              <label htmlFor="entrevistaUbicacion" className="form-label small mb-1">Lugar</label>
              <input
                type="text"
                id="entrevistaUbicacion"
                className={`form-control form-control-sm ${errores.ubicacion ? 'is-invalid' : ''}`}
                maxLength={300}
                placeholder="Oficina, sala..."
                value={ubicacion}
                onChange={(e) => setUbicacion(e.target.value)}
              />
              {errores.ubicacion && <div className="invalid-feedback">{errores.ubicacion}</div>}
            </>
          )}
        </div>
        <div className="col-12">
          <span className="form-label small mb-1 d-block">Participantes</span>
          {candidato && (
            <div className="small mb-1">
              <i className="bi bi-person-check" aria-hidden="true"></i> Candidato: {candidato.nombre}
              {candidato.correo && <span className="text-muted"> ({candidato.correo})</span>} · siempre recibe la invitación
            </div>
          )}
          <label htmlFor="entrevistaInvitados" className="visually-hidden">Participantes adicionales</label>
          <input
            type="text"
            id="entrevistaInvitados"
            className={`form-control form-control-sm ${errores.invitados ? 'is-invalid' : ''}`}
            placeholder="Correos adicionales separados por coma (opcional)"
            aria-describedby="entrevistaInvitadosAyuda"
            value={invitados}
            onChange={(e) => setInvitados(e.target.value)}
          />
          {errores.invitados
            ? <div className="invalid-feedback">{errores.invitados}</div>
            : <div id="entrevistaInvitadosAyuda" className="form-text">Tú quedas como organizador: el evento se crea en tu Google Calendar.</div>}
        </div>
      </div>
      <div className="d-flex justify-content-end gap-2 mt-3">
        <button type="button" className="btn btn-sm btn-outline-secondary" onClick={onCancelar} disabled={enviando}>
          Volver
        </button>
        <button type="submit" className="btn btn-sm" style={{ backgroundColor: '#445664', color: '#FFFFFF' }} disabled={enviando}>
          {enviando ? 'Guardando...' : entrevista ? 'Guardar nueva fecha' : 'Agendar'}
        </button>
      </div>
    </form>
  );
}

export default EntrevistaForm;
