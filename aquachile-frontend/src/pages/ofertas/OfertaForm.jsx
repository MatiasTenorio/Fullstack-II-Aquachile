import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import { ApiError } from '../../services/api';
import { CARGOS_POR_FAMILIA, FAMILIAS_CARGO, MODALIDADES_OFERTA } from '../../data/catalogos';

const VACIA = {
  familiaCargo: '', cargo: '', ubicacion: '', modalidad: 'PRESENCIAL', cupos: '1', descripcion: '',
  funciones: '', requisitos: '', beneficios: '', sueldoMin: '', sueldoMax: '', fechaCierre: '',
};
const OBLIGATORIOS = {
  familiaCargo: 'Selecciona el área', cargo: 'Selecciona el cargo', ubicacion: 'Escribe la ubicación',
  descripcion: 'Escribe la descripción', funciones: 'Indica al menos una función',
  requisitos: 'Indica al menos un requisito', beneficios: 'Indica al menos un beneficio',
};

// Formulario para crear (/ofertas/nueva) o editar (/ofertas/:id/editar) una oferta.
// Las ofertas nuevas quedan como borrador; se publican desde el listado.
function OfertaForm() {
  const { id } = useParams();
  const editando = Boolean(id);
  const { api } = useAuth();
  const navigate = useNavigate();
  const [datos, setDatos] = useState(VACIA);
  const [errores, setErrores] = useState({});
  const [errorGeneral, setErrorGeneral] = useState('');
  const [cargando, setCargando] = useState(editando);
  const [guardando, setGuardando] = useState(false);

  useEffect(() => {
    if (!editando) return undefined;
    let cancelado = false;
    api(`/ofertas/${id}`)
      .then((o) => {
        if (cancelado) return;
        setDatos({
          familiaCargo: o.familiaCargo, cargo: o.cargo, ubicacion: o.ubicacion, modalidad: o.modalidad,
          cupos: String(o.cupos), descripcion: o.descripcion, funciones: o.funciones, requisitos: o.requisitos,
          beneficios: o.beneficios, sueldoMin: String(o.sueldoMin), sueldoMax: o.sueldoMax ? String(o.sueldoMax) : '',
          fechaCierre: o.fechaCierre ?? '',
        });
      })
      .catch((e) => {
        if (!cancelado) setErrorGeneral(e instanceof ApiError ? e.message : 'No se pudo cargar la oferta.');
      })
      .finally(() => {
        if (!cancelado) setCargando(false);
      });
    return () => {
      cancelado = true;
    };
  }, [api, editando, id]);

  const cambiar = (e) => {
    const { name, value } = e.target;
    // El cargo depende del área: si cambia el área, se vuelve a elegir el cargo
    setDatos((prev) => ({ ...prev, [name]: value, ...(name === 'familiaCargo' ? { cargo: '' } : {}) }));
  };

  const validar = () => {
    const nuevos = {};
    Object.entries(OBLIGATORIOS).forEach(([campo, mensaje]) => {
      if (!String(datos[campo]).trim()) nuevos[campo] = mensaje;
    });
    const cupos = Number(datos.cupos);
    if (!Number.isInteger(cupos) || cupos < 1) nuevos.cupos = 'Debe haber al menos 1 cupo';
    const minimo = Number(datos.sueldoMin);
    if (!datos.sueldoMin || !(minimo > 0)) nuevos.sueldoMin = 'Indica un sueldo mayor que 0';
    if (datos.sueldoMax && Number(datos.sueldoMax) < minimo) nuevos.sueldoMax = 'No puede ser menor que el mínimo';
    if (datos.fechaCierre && datos.fechaCierre < new Date().toLocaleDateString('sv-SE')) nuevos.fechaCierre = 'La fecha de cierre no puede estar en el pasado';
    setErrores(nuevos);
    return Object.keys(nuevos).length === 0;
  };

  const guardar = async (e) => {
    e.preventDefault();
    setErrorGeneral('');
    if (!validar()) return;
    setGuardando(true);
    try {
      await api(editando ? `/ofertas/${id}` : '/ofertas', {
        method: editando ? 'PUT' : 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          ...datos,
          cupos: Number(datos.cupos),
          sueldoMin: Number(datos.sueldoMin),
          sueldoMax: datos.sueldoMax ? Number(datos.sueldoMax) : null,
          fechaCierre: datos.fechaCierre || null,
        }),
      });
      navigate('/ofertas');
    } catch (err) {
      const campos = err instanceof ApiError ? err.campos : {};
      if (Object.keys(campos).length > 0) setErrores(campos);
      else setErrorGeneral(err instanceof ApiError ? err.message : 'No se pudo guardar la oferta.');
      setGuardando(false);
    }
  };

  const campo = (nombre, etiqueta, props = {}) => (
    <>
      <label htmlFor={nombre} className="form-label">{etiqueta} <span className="text-danger">*</span></label>
      <input id={nombre} name={nombre} className={`form-control ${errores[nombre] ? 'is-invalid' : ''}`} value={datos[nombre]} onChange={cambiar} {...props} />
      {errores[nombre] && <div className="invalid-feedback">{errores[nombre]}</div>}
    </>
  );

  const lista = (nombre, etiqueta) => (
    <div className="mb-3">
      <label htmlFor={nombre} className="form-label">{etiqueta} <span className="text-danger">*</span></label>
      <textarea id={nombre} name={nombre} rows={4} className={`form-control ${errores[nombre] ? 'is-invalid' : ''}`} value={datos[nombre]} onChange={cambiar} />
      {errores[nombre] ? <div className="invalid-feedback">{errores[nombre]}</div> : <div className="form-text">Escribe uno por línea.</div>}
    </div>
  );

  if (cargando) return <div className="container py-4"><p className="text-muted">Cargando oferta...</p></div>;

  return (
    <div className="container py-4 text-start" style={{ maxWidth: '860px' }}>
      <h2 className="fw-bold" style={{ color: '#445664' }}>{editando ? 'Editar oferta' : 'Nueva oferta'}</h2>
      <p className="text-muted">
        {editando ? 'Los cambios se ven en el portal apenas guardes si la oferta está publicada.' : 'La oferta queda como borrador hasta que la publiques desde el listado.'}
      </p>
      {errorGeneral && <div className="alert alert-danger" role="alert">{errorGeneral}</div>}

      <form onSubmit={guardar} noValidate className="card shadow-sm p-4">
        <div className="row g-3 mb-3">
          <div className="col-md-6">
            <label htmlFor="familiaCargo" className="form-label">Área (familia de cargo) <span className="text-danger">*</span></label>
            <select id="familiaCargo" name="familiaCargo" className={`form-select ${errores.familiaCargo ? 'is-invalid' : ''}`} value={datos.familiaCargo} onChange={cambiar}>
              <option value="">Seleccione una opción</option>
              {FAMILIAS_CARGO.map((f) => <option key={f} value={f}>{f}</option>)}
            </select>
            {errores.familiaCargo && <div className="invalid-feedback">{errores.familiaCargo}</div>}
          </div>
          <div className="col-md-6">
            <label htmlFor="cargo" className="form-label">Cargo <span className="text-danger">*</span></label>
            <select id="cargo" name="cargo" className={`form-select ${errores.cargo ? 'is-invalid' : ''}`} value={datos.cargo} onChange={cambiar} disabled={!datos.familiaCargo}>
              <option value="">Seleccione una opción</option>
              {(CARGOS_POR_FAMILIA[datos.familiaCargo] ?? []).map((c) => <option key={c} value={c}>{c}</option>)}
            </select>
            {errores.cargo && <div className="invalid-feedback">{errores.cargo}</div>}
          </div>
          <div className="col-md-6">{campo('ubicacion', 'Ubicación', { placeholder: 'Puerto Montt, Región de Los Lagos' })}</div>
          <div className="col-md-3">
            <label htmlFor="modalidad" className="form-label">Modalidad <span className="text-danger">*</span></label>
            <select id="modalidad" name="modalidad" className="form-select" value={datos.modalidad} onChange={cambiar}>
              {Object.entries(MODALIDADES_OFERTA).map(([valor, etiqueta]) => <option key={valor} value={valor}>{etiqueta}</option>)}
            </select>
          </div>
          <div className="col-md-3">{campo('cupos', 'Cupos', { type: 'number', min: 1 })}</div>
          <div className="col-md-6">{campo('sueldoMin', 'Sueldo bruto mínimo (CLP)', { type: 'number', min: 1, step: 1000 })}</div>
          <div className="col-md-6">
            <label htmlFor="sueldoMax" className="form-label">Sueldo bruto máximo (CLP)</label>
            <input id="sueldoMax" name="sueldoMax" type="number" min={1} step={1000} className={`form-control ${errores.sueldoMax ? 'is-invalid' : ''}`} value={datos.sueldoMax} onChange={cambiar} />
            {errores.sueldoMax ? <div className="invalid-feedback">{errores.sueldoMax}</div> : <div className="form-text">Déjalo vacío si el sueldo es un monto fijo.</div>}
          </div>
          <div className="col-md-6">
            <label htmlFor="fechaCierre" className="form-label">Postulaciones hasta</label>
            <input id="fechaCierre" name="fechaCierre" type="date" className={`form-control ${errores.fechaCierre ? 'is-invalid' : ''}`} value={datos.fechaCierre} onChange={cambiar} />
            {errores.fechaCierre ? <div className="invalid-feedback">{errores.fechaCierre}</div> : <div className="form-text">Opcional. Después de esta fecha la oferta deja de aparecer en el portal.</div>}
          </div>
        </div>

        <div className="mb-3">
          <label htmlFor="descripcion" className="form-label">Descripción <span className="text-danger">*</span></label>
          <textarea id="descripcion" name="descripcion" rows={3} className={`form-control ${errores.descripcion ? 'is-invalid' : ''}`} value={datos.descripcion} onChange={cambiar} />
          {errores.descripcion && <div className="invalid-feedback">{errores.descripcion}</div>}
        </div>
        {lista('funciones', 'Funciones principales')}
        {lista('requisitos', 'Requisitos')}
        {lista('beneficios', 'Beneficios')}

        <div className="d-flex justify-content-end gap-2">
          <Link to="/ofertas" className="btn btn-outline-secondary">Cancelar</Link>
          <button type="submit" className="btn" style={{ backgroundColor: '#445664', color: '#FFFFFF' }} disabled={guardando}>
            {guardando ? 'Guardando...' : editando ? 'Guardar cambios' : 'Crear oferta'}
          </button>
        </div>
      </form>
    </div>
  );
}

export default OfertaForm;
