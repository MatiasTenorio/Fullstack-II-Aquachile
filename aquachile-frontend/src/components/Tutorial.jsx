import { useEffect, useState } from 'react';
import { ROLES } from '../data/catalogos';
import './Tutorial.css';

// Recorrido introductorio de cada perfil interno: qué puede hacer, dónde está cada cosa y el primer paso.
const PASOS = {
  [ROLES.ANALISTA]: [
    { titulo: 'Bienvenida', texto: 'Como analista de reclutamiento gestionas el proceso desde la oferta hasta la solicitud de evaluación. El menú de la izquierda reúne todas tus secciones.' },
    { titulo: 'Ofertas laborales', texto: 'En "Ofertas laborales" creas ofertas (quedan como borrador), las publicas en el portal, las retiras o las cierras por falta de cupos o decisión administrativa.' },
    { titulo: 'Postulaciones', texto: 'Cada postulación del portal crea su carpeta privada con el CV. Revísala, usa el análisis con IA como apoyo y decide tú: crear la solicitud o descartar (el postulante recibe un correo respetuoso).' },
    { titulo: 'Solicitudes y tablero', texto: 'Al crear una solicitud eliges al evaluador. En "Tablero" ves todas por estado y en cada solicitud puedes dejar observaciones en la bitácora.' },
    { titulo: 'Gestión y asistente', texto: 'En "Gestión" están los indicadores, la carga por evaluador y los casos atrasados. Si tienes dudas, el botón "Asistente" responde sobre el sistema.' },
  ],
  [ROLES.EVALUADOR]: [
    { titulo: 'Bienvenida', texto: 'Como profesional evaluador ves solo las solicitudes que tienes asignadas. Al iniciar sesión se conecta tu Google Calendar para las entrevistas.' },
    { titulo: 'Agendar la entrevista', texto: 'En el detalle de la solicitud o en "Calendario" eliges fecha, hora y participantes. Si es online, Google crea el enlace de Meet y envía las invitaciones.' },
    { titulo: 'Tablero', texto: 'En "Tablero" mueves tus solicitudes entre estados (arrastrando o con "Mover a"). Pausar pide un motivo y finalizar pide el resultado general.' },
    { titulo: 'Carpeta privada', texto: 'Sube el informe psicolaboral y, si el candidato lo autorizó, las anotaciones o la transcripción de la entrevista. Todo queda en la carpeta privada del proceso.' },
    { titulo: 'Finalizar', texto: 'Con el informe subido, elige el resultado general y finaliza. El candidato y el analista reciben un aviso por correo.' },
  ],
  [ROLES.JEFATURA]: [
    { titulo: 'Bienvenida', texto: 'Como jefatura tienes acceso de consulta: ves el avance de todos los procesos, pero no modificas evaluaciones.' },
    { titulo: 'Panel de gestión', texto: 'En "Gestión" están los indicadores con datos reales, la carga de trabajo de cada evaluador y los casos atrasados. Puedes filtrar por evaluador y por fechas.' },
    { titulo: 'Tablero y solicitudes', texto: 'En "Tablero" ves las solicitudes por estado y en cada una su bitácora. Los CV, informes y anotaciones son privados del analista y del evaluador.' },
  ],
  [ROLES.ADMIN]: [
    { titulo: 'Bienvenida', texto: 'Como administrador gestionas las cuentas: creas usuarios con correo @aquachile.cl, asignas roles y activas o desactivas cuentas.' },
    { titulo: 'Historial y correos', texto: 'En "Historial de acciones" ves qué hizo cada usuario y cuándo. En "Correos enviados" revisas el resultado de cada aviso enviado por Resend.' },
  ],
};

const clave = (rol) => `aquachile.tutorial.${rol}`;

// Se abre solo la primera vez que cada perfil entra (se recuerda en este navegador) y con el botón "Tutorial".
function Tutorial({ rol, abierto: abiertoExterno, onCerrar }) {
  const pasos = PASOS[rol] ?? [];
  const [primeraVez, setPrimeraVez] = useState(() => {
    try {
      return pasos.length > 0 && !localStorage.getItem(clave(rol));
    } catch {
      return false;
    }
  });
  const [paso, setPaso] = useState(0);
  const abierto = (abiertoExterno || primeraVez) && pasos.length > 0;

  useEffect(() => {
    if (abiertoExterno) setPaso(0);
  }, [abiertoExterno]);

  if (!abierto) return null;

  const cerrar = () => {
    try {
      localStorage.setItem(clave(rol), 'visto');
    } catch {
      // sin almacenamiento: el tutorial podría volver a mostrarse en la próxima visita
    }
    setPrimeraVez(false);
    setPaso(0);
    onCerrar?.();
  };
  const ultimo = paso === pasos.length - 1;

  return (
    <div className="tutorial-fondo">
      <div className="tutorial" role="dialog" aria-modal="true" aria-labelledby="tutorial-titulo">
        <div className="small text-muted">Paso {paso + 1} de {pasos.length}</div>
        <h2 id="tutorial-titulo" className="h5 fw-bold mt-1">{pasos[paso].titulo}</h2>
        <p className="mb-3">{pasos[paso].texto}</p>
        <div className="tutorial-puntos" aria-hidden="true">
          {pasos.map((p, i) => <span key={p.titulo} className={i === paso ? 'activo' : ''} />)}
        </div>
        <div className="d-flex justify-content-between mt-3">
          <button type="button" className="btn btn-sm btn-link text-muted" onClick={cerrar}>Saltar</button>
          <div className="d-flex gap-2">
            {paso > 0 && <button type="button" className="btn btn-sm btn-outline-secondary" onClick={() => setPaso(paso - 1)}>Anterior</button>}
            <button type="button" className="btn btn-sm btn-primary" onClick={ultimo ? cerrar : () => setPaso(paso + 1)}>
              {ultimo ? 'Comenzar' : 'Siguiente'}
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}

export default Tutorial;
