import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { ApiError } from '../services/api';
import { DOMINIO_CORPORATIVO, esCorreoCorporativo, rutaInicio } from '../data/catalogos';
import { redirigir } from '../utils/navegador';
import logo from '../assets/aquachile-logo.png';

const PASOS = [
  'La aplicación envía a la persona al proveedor de identidad corporativo',
  'El proveedor valida la cuenta @aquachile.cl y entrega un código de un solo uso',
  'La aplicación canjea el código por su sesión (JWT) y aplica los permisos del rol',
];

// SIMULACIÓN ACADÉMICA del acceso con Microsoft Entra ID: muestra los pasos del flujo OpenID Connect
// con código de autorización, usando las cuentas del sistema. No se conecta a Microsoft.
function AccesoCorporativo() {
  const { loginCorporativo } = useAuth();
  const navigate = useNavigate();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [errores, setErrores] = useState({});
  const [error, setError] = useState('');
  const [paso, setPaso] = useState(0);

  const enviar = async (e) => {
    e.preventDefault();
    const nuevos = {};
    if (!esCorreoCorporativo(email)) nuevos.email = `Usa tu cuenta corporativa @${DOMINIO_CORPORATIVO}`;
    if (!password) nuevos.password = 'Ingresa tu contraseña';
    setErrores(nuevos);
    setError('');
    if (Object.keys(nuevos).length > 0) return;
    try {
      const usuario = await loginCorporativo(email.trim(), password, setPaso);
      if (usuario?.googleUrl) {
        redirigir(usuario.googleUrl);
        return;
      }
      navigate(rutaInicio(usuario?.rol));
    } catch (err) {
      setPaso(0);
      setError(err instanceof ApiError && err.status === 401 ? 'Cuenta o contraseña incorrectas'
        : err instanceof ApiError ? err.message : 'No se pudo completar el acceso corporativo.');
    }
  };

  return (
    <div className="container py-5" style={{ maxWidth: 560 }}>
      <div className="text-center mb-3"><img src={logo} alt="AquaChile" style={{ maxWidth: 200 }} /></div>
      <div className="alert alert-warning small" role="note">
        <strong>Simulación académica</strong> del acceso corporativo con Microsoft Entra ID. Esta página no es un
        servicio de Microsoft ni se conecta a sus sistemas: reproduce los pasos del flujo usando las cuentas del prototipo.
      </div>
      <div className="card shadow-sm p-4 text-start">
        <h2 className="h5 fw-bold">Acceso corporativo</h2>
        <ol className="small text-muted ps-3">
          {PASOS.map((texto, i) => (
            <li key={texto} className={paso > i ? 'text-success fw-semibold' : ''}>
              {texto}{paso > i && ' ✓'}
            </li>
          ))}
        </ol>
        <form onSubmit={enviar} noValidate>
          <div className="mb-3">
            <label htmlFor="corpEmail" className="form-label">Cuenta corporativa</label>
            <input id="corpEmail" type="email" className={`form-control ${errores.email ? 'is-invalid' : ''}`}
              placeholder={`nombre@${DOMINIO_CORPORATIVO}`} value={email} onChange={(e) => setEmail(e.target.value)} />
            {errores.email && <div className="invalid-feedback">{errores.email}</div>}
          </div>
          <div className="mb-3">
            <label htmlFor="corpPassword" className="form-label">Contraseña</label>
            <input id="corpPassword" type="password" className={`form-control ${errores.password ? 'is-invalid' : ''}`}
              value={password} onChange={(e) => setPassword(e.target.value)} />
            {errores.password && <div className="invalid-feedback">{errores.password}</div>}
          </div>
          {error && <div className="alert alert-danger py-2">{error}</div>}
          <button type="submit" className="btn btn-dark w-100" disabled={paso > 0 && paso < 3}>
            {paso > 0 && paso < 3 ? 'Validando...' : 'Continuar'}
          </button>
        </form>
        <div className="text-center mt-3 small"><Link to="/login">Volver al inicio de sesión</Link></div>
      </div>
    </div>
  );
}

export default AccesoCorporativo;
