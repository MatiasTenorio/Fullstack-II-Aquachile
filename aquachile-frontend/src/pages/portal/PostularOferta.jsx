import { useEffect, useRef, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ApiError } from '../../services/api';
import { obtenerOfertaPublica, postular } from '../../services/portal';
import { MODALIDADES_OFERTA } from '../../data/catalogos';

const EXTENSIONES_CV = ['pdf', 'doc', 'docx'];
const TAMANO_MAXIMO_CV = 5 * 1024 * 1024; // 5 MB, el mismo límite del backend
const FORMATO_CORREO = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const FORMATO_TELEFONO = /^\+?[0-9 ()-]{8,20}$/;
const VACIO = { nombre: '', correo: '', telefono: '', aceptaTerminos: false, cv: null };

// Formulario público de postulación: datos mínimos del postulante y su CV.
function PostularOferta() {
  const { id } = useParams();
  const [oferta, setOferta] = useState(null);
  const [errorOferta, setErrorOferta] = useState('');
  const [datos, setDatos] = useState(VACIO);
  const [errores, setErrores] = useState({});
  const [errorGeneral, setErrorGeneral] = useState('');
  const [enviando, setEnviando] = useState(false);
  const [resultado, setResultado] = useState(null); // { id, mensaje }
  const inputCv = useRef(null);

  useEffect(() => {
    let cancelado = false;
    obtenerOfertaPublica(id)
      .then((o) => {
        if (!cancelado) setOferta(o);
      })
      .catch((e) => {
        if (!cancelado) setErrorOferta(e instanceof ApiError ? e.message : 'No se pudo cargar la oferta.');
      });
    return () => {
      cancelado = true;
    };
  }, [id]);

  const cambiar = (e) => {
    const { name, value, type, checked } = e.target;
    setDatos((prev) => ({ ...prev, [name]: type === 'checkbox' ? checked : value }));
  };

  const validar = () => {
    const nuevos = {};
    if (!datos.nombre.trim()) nuevos.nombre = 'Escribe tu nombre completo';
    if (!datos.correo.trim()) nuevos.correo = 'Escribe tu correo';
    else if (!FORMATO_CORREO.test(datos.correo.trim())) nuevos.correo = 'Ingresa un correo válido, por ejemplo nombre@dominio.cl';
    if (!datos.telefono.trim()) nuevos.telefono = 'Escribe tu teléfono';
    else if (!FORMATO_TELEFONO.test(datos.telefono.trim())) nuevos.telefono = 'Ingresa un teléfono válido, por ejemplo +56 9 1234 5678';
    if (!datos.cv) {
      nuevos.cv = 'Adjunta tu CV';
    } else {
      const extension = datos.cv.name.split('.').pop().toLowerCase();
      if (!EXTENSIONES_CV.includes(extension)) nuevos.cv = 'El CV debe ser un archivo PDF, DOC o DOCX';
      else if (datos.cv.size > TAMANO_MAXIMO_CV) nuevos.cv = 'El CV no puede superar los 5 MB';
    }
    if (!datos.aceptaTerminos) nuevos.aceptaTerminos = 'Debes aceptar el uso de tus datos para postular';
    setErrores(nuevos);
    return Object.keys(nuevos).length === 0;
  };

  const enviar = async (e) => {
    e.preventDefault();
    setErrorGeneral('');
    if (!validar()) return;

    const formulario = new FormData();
    formulario.append('nombre', datos.nombre.trim());
    formulario.append('correo', datos.correo.trim());
    formulario.append('telefono', datos.telefono.trim());
    formulario.append('aceptaTerminos', 'true');
    formulario.append('cv', datos.cv);

    setEnviando(true);
    try {
      setResultado(await postular(id, formulario));
    } catch (err) {
      const campos = err instanceof ApiError ? err.campos : {};
      if (Object.keys(campos).length > 0) setErrores(campos);
      else setErrorGeneral(err instanceof ApiError ? err.message : 'No se pudo enviar tu postulación. Intenta nuevamente.');
    } finally {
      setEnviando(false);
    }
  };

  if (errorOferta) {
    return (
      <main className="portal-contenido pt-4">
        <div className="alert alert-warning" role="alert">{errorOferta}</div>
        <Link to="/empleos">Ver todas las ofertas</Link>
      </main>
    );
  }

  if (resultado) {
    return (
      <main className="portal-contenido pt-5" style={{ maxWidth: '640px' }}>
        <div className="oferta-detalle text-center">
          <i className="bi bi-check-circle-fill fs-1" style={{ color: '#198754' }} aria-hidden="true"></i>
          <h1 className="h4 fw-bold mt-2" style={{ color: '#1b2f4b' }}>¡Postulación enviada!</h1>
          <p className="mb-1">{resultado.mensaje}</p>
          <p className="text-muted">Número de postulación: <strong>{resultado.id}</strong></p>
          <Link to="/empleos" className="btn btn-postular">Ver más ofertas</Link>
        </div>
      </main>
    );
  }

  return (
    <main className="portal-contenido pt-4" style={{ maxWidth: '720px' }}>
      <Link to={`/empleos/${id}`} className="d-inline-block mb-3"><i className="bi bi-arrow-left" aria-hidden="true"></i> Volver a la oferta</Link>

      <form onSubmit={enviar} noValidate className="oferta-detalle">
        <h1 className="h4 fw-bold mb-1" style={{ color: '#1b2f4b' }}>Postular</h1>
        {oferta && (
          <p className="text-muted">
            {oferta.cargo} · {oferta.ubicacion} · {MODALIDADES_OFERTA[oferta.modalidad] ?? oferta.modalidad}
          </p>
        )}

        {errorGeneral && <div className="alert alert-danger" role="alert">{errorGeneral}</div>}

        <div className="mb-3">
          <label htmlFor="nombre" className="form-label">Nombre completo <span className="text-danger">*</span></label>
          <input id="nombre" name="nombre" className={`form-control ${errores.nombre ? 'is-invalid' : ''}`} autoComplete="name" value={datos.nombre} onChange={cambiar} />
          {errores.nombre && <div className="invalid-feedback">{errores.nombre}</div>}
        </div>
        <div className="row">
          <div className="col-md-6 mb-3">
            <label htmlFor="correo" className="form-label">Correo electrónico <span className="text-danger">*</span></label>
            <input id="correo" name="correo" type="email" className={`form-control ${errores.correo ? 'is-invalid' : ''}`} autoComplete="email" value={datos.correo} onChange={cambiar} />
            {errores.correo && <div className="invalid-feedback">{errores.correo}</div>}
          </div>
          <div className="col-md-6 mb-3">
            <label htmlFor="telefono" className="form-label">Teléfono <span className="text-danger">*</span></label>
            <input id="telefono" name="telefono" type="tel" className={`form-control ${errores.telefono ? 'is-invalid' : ''}`} autoComplete="tel" placeholder="+56 9 1234 5678" value={datos.telefono} onChange={cambiar} />
            {errores.telefono && <div className="invalid-feedback">{errores.telefono}</div>}
          </div>
        </div>
        <div className="mb-3">
          <label htmlFor="cv" className="form-label">CV <span className="text-danger">*</span></label>
          <input
            id="cv"
            type="file"
            accept=".pdf,.doc,.docx"
            ref={inputCv}
            className={`form-control ${errores.cv ? 'is-invalid' : ''}`}
            onChange={(e) => setDatos((prev) => ({ ...prev, cv: e.target.files[0] ?? null }))}
          />
          {errores.cv ? <div className="invalid-feedback">{errores.cv}</div> : <div className="form-text">PDF, DOC o DOCX de hasta 5 MB.</div>}
        </div>
        <div className="form-check mb-4">
          <input id="aceptaTerminos" name="aceptaTerminos" type="checkbox" className={`form-check-input ${errores.aceptaTerminos ? 'is-invalid' : ''}`} checked={datos.aceptaTerminos} onChange={cambiar} />
          <label htmlFor="aceptaTerminos" className="form-check-label">
            Acepto que AquaChile use mis datos y mi CV solo para este proceso de selección.
          </label>
          {errores.aceptaTerminos && <div className="invalid-feedback">{errores.aceptaTerminos}</div>}
        </div>
        <button type="submit" className="btn btn-postular w-100" disabled={enviando}>
          {enviando ? 'Enviando postulación...' : 'Enviar postulación'}
        </button>
      </form>
    </main>
  );
}

export default PostularOferta;
