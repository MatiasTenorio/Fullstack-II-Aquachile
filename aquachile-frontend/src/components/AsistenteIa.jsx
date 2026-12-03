import { Fragment, useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { ApiError } from '../services/api';
import AvisoUsoIa from './AvisoUsoIa';
import { ROLES } from '../data/catalogos';
import './AsistenteIa.css';

const MAX_MENSAJES = 12; // lo que acepta el backend por conversación

const SUGERENCIAS = {
  [ROLES.ANALISTA]: ['¿Qué postulaciones tengo por revisar?', '¿Qué solicitudes siguen sin entrevista?', '¿Cómo publico una oferta?'],
  [ROLES.EVALUADOR]: ['¿Qué tengo pendiente esta semana?', '¿Cómo agendo una entrevista?', '¿Qué necesito para finalizar una solicitud?'],
  [ROLES.ADMIN]: ['¿Cuántas cuentas activas hay?', '¿Cómo desactivo a un usuario?', '¿Dónde veo lo que hizo cada usuario?'],
};

// Convierte las rutas del sistema que nombra la respuesta ("/solicitudes/12") en enlaces.
const RUTA = /(\/(?:solicitudes|postulaciones|ofertas|candidatos|calendario|usuarios|acciones|dashboard|empleos)(?:\/[\w-]+)*)/g;

export function conEnlaces(texto, alNavegar) {
  return texto.split(RUTA).map((parte, i) => (i % 2 === 1
    ? <Link key={i} to={parte} onClick={alNavegar}>{parte}</Link>
    : <Fragment key={i}>{parte}</Fragment>));
}

// El modelo a veces responde con Markdown: **negrita**, `código` y títulos con #.
// Se muestra la negrita, se quitan las comillas invertidas y los # y las rutas quedan como enlaces.
const MARCA = /(\*\*[^*]+\*\*|`[^`]+`)/g;

export function formatearRespuesta(texto, alNavegar) {
  const limpio = texto.replace(/^#{1,6}\s+/gm, '');
  return limpio.split(MARCA).map((parte, i) => {
    if (parte.startsWith('**') && parte.endsWith('**') && parte.length > 4) {
      return <strong key={i}>{conEnlaces(parte.slice(2, -2), alNavegar)}</strong>;
    }
    if (parte.startsWith('`') && parte.endsWith('`') && parte.length > 2) {
      return <Fragment key={i}>{conEnlaces(parte.slice(1, -1), alNavegar)}</Fragment>;
    }
    return <Fragment key={i}>{conEnlaces(parte, alNavegar)}</Fragment>;
  });
}

// Asistente de orientación y tareas. Si la IA no está configurada en el servidor, el panel lo explica.
function AsistenteIa() {
  const { api, usuarioActual } = useAuth();
  const [estado, setEstado] = useState(null); // null mientras se consulta; incluye el uso diario
  const [abierto, setAbierto] = useState(false);
  const [mensajes, setMensajes] = useState([]);
  const [texto, setTexto] = useState('');
  const [enviando, setEnviando] = useState(false);
  const [error, setError] = useState('');
  const final = useRef(null);

  useEffect(() => {
    let cancelado = false;
    api('/ia/estado')
      .then((respuesta) => {
        if (!cancelado) setEstado(respuesta ?? { disponible: false });
      })
      .catch(() => {
        if (!cancelado) setEstado({ disponible: false });
      });
    return () => {
      cancelado = true;
    };
  }, [api]);

  useEffect(() => {
    final.current?.scrollIntoView?.({ block: 'end' });
  }, [mensajes, enviando]);

  if (estado === null) return null;
  const disponible = Boolean(estado.disponible);

  const preguntar = async (pregunta) => {
    const limpia = pregunta.trim();
    if (!limpia || enviando) return;
    const conversacion = [...mensajes, { rol: 'usuario', texto: limpia }];
    setMensajes(conversacion);
    setTexto('');
    setError('');
    setEnviando(true);
    try {
      const { respuesta } = await api('/asistente/mensajes', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ mensajes: conversacion.slice(-MAX_MENSAJES) }),
      });
      setMensajes([...conversacion, { rol: 'asistente', texto: respuesta }]);
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'El asistente no pudo responder.');
    } finally {
      setEnviando(false);
      // Actualiza el aviso del límite diario
      api('/ia/estado').then((nuevo) => nuevo && setEstado(nuevo)).catch(() => {});
    }
  };

  const enviar = (e) => {
    e.preventDefault();
    preguntar(texto);
  };

  if (!abierto) {
    return (
      <button type="button" className="asistente-boton" onClick={() => setAbierto(true)}>
        <i className="bi bi-stars" aria-hidden="true"></i> Asistente
      </button>
    );
  }

  return (
    <section className="asistente-panel" aria-label="Asistente de IA">
      <header className="asistente-cabecera">
        <strong><i className="bi bi-stars" aria-hidden="true"></i> Asistente AquaChile</strong>
        <div>
          {mensajes.length > 0 && (
            <button type="button" title="Nueva conversación" aria-label="Nueva conversación" onClick={() => { setMensajes([]); setError(''); }}>
              <i className="bi bi-arrow-counterclockwise" aria-hidden="true"></i>
            </button>
          )}
          <button type="button" aria-label="Cerrar asistente" onClick={() => setAbierto(false)}>
            <i className="bi bi-x-lg" aria-hidden="true"></i>
          </button>
        </div>
      </header>

      <div className="asistente-mensajes" aria-live="polite">
        {disponible && <AvisoUsoIa uso={estado.uso} className="mb-2" />}
        {!disponible && (
          <div className="asistente-mensaje asistente">
            El asistente de IA no está activado en este servidor. Para activarlo hay que configurar la clave de Groq
            en el backend (instrucciones en doc/ia-groq.md).
          </div>
        )}
        {disponible && mensajes.length === 0 && (
          <>
            <div className="asistente-mensaje asistente">
              Hola. Puedo explicarte cómo usar el sistema y contarte qué tienes pendiente. ¿En qué te ayudo?
            </div>
            <div className="asistente-sugerencias d-flex flex-column gap-1">
              {(SUGERENCIAS[usuarioActual?.rol] ?? []).map((s) => (
                <button key={s} type="button" className="btn btn-sm btn-outline-secondary" onClick={() => preguntar(s)}>{s}</button>
              ))}
            </div>
          </>
        )}
        {mensajes.map((m, i) => (
          <div key={i} className={`asistente-mensaje ${m.rol}`}>
            {m.rol === 'asistente' ? formatearRespuesta(m.texto, () => setAbierto(false)) : m.texto}
          </div>
        ))}
        {enviando && <div className="asistente-mensaje asistente text-muted">Escribiendo...</div>}
        {error && <div className="alert alert-danger py-1 px-2 small mb-0" role="alert">{error}</div>}
        <div ref={final}></div>
      </div>

      {disponible && <form className="asistente-pie" onSubmit={enviar}>
        <div className="input-group input-group-sm">
          <input
            className="form-control"
            placeholder="Escribe tu pregunta..."
            aria-label="Pregunta para el asistente"
            maxLength={1500}
            value={texto}
            onChange={(e) => setTexto(e.target.value)}
          />
          <button type="submit" className="btn" style={{ backgroundColor: '#6f42c1', color: '#FFFFFF' }} disabled={!texto.trim() || enviando || estado.uso?.nivel === 'AGOTADO'} aria-label="Enviar pregunta">
            <i className="bi bi-send" aria-hidden="true"></i>
          </button>
        </div>
        <p className="asistente-nota">
          Respuestas generadas con IA (Groq): pueden tener errores. No escribas datos personales de candidatos.
        </p>
      </form>}
    </section>
  );
}

export default AsistenteIa;
