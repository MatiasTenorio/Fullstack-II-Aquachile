import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { ApiError } from '../services/api';
import { DOMINIO_CORPORATIVO, esCorreoCorporativo, rutaInicio } from '../data/catalogos';
import { redirigir } from '../utils/navegador';
// Las imágenes se importan para que Vite las incluya al compilar (una ruta escrita a mano solo funciona en desarrollo)
import fondo from '../assets/fondo-login.jpg';
import logo from '../assets/aquachile-logo.png';

function Login() {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [errores, setErrores] = useState({});
  const [enviando, setEnviando] = useState(false);
  const { login } = useAuth();
  const navigate = useNavigate();

  const handleSubmit = async (e) => {
    e.preventDefault();
    const nuevos = {};
    if (!email.trim()) nuevos.email = 'Ingresa tu correo corporativo';
    else if (!esCorreoCorporativo(email)) nuevos.email = `Usa tu correo corporativo @${DOMINIO_CORPORATIVO}`;
    if (!password.trim()) nuevos.password = 'Ingresa tu contraseña';
    setErrores(nuevos);
    setError('');
    if (Object.keys(nuevos).length > 0) return;
    setEnviando(true);
    try {
      const usuario = await login(email.trim(), password);
      // Evaluador sin Google Calendar conectado (o con el permiso vencido): pasa por Google y vuelve al inicio
      if (usuario?.googleUrl) {
        redirigir(usuario.googleUrl);
        return;
      }
      // Todos los roles parten en el dashboard
      navigate(rutaInicio(usuario?.rol));
    } catch (err) {
      if (err instanceof ApiError && err.status === 401) {
        setError('Correo o contraseña incorrectos');
      } else {
        setError(err instanceof ApiError ? err.message : 'No se pudo iniciar sesión. Intenta nuevamente.');
      }
    } finally {
      setEnviando(false);
    }
  };

  return (
    <div
      className="d-flex justify-content-center align-items-center min-vh-100"
      style={{
        position: 'fixed',
        inset: 0,
        background: `url(${fondo}) center/cover`
      }}
    >
      <div className="card shadow p-4" style={{ maxWidth: '420px', width: '100%' }}>
        <div className="text-center mb-3">
          <img src={logo} alt="AquaChile" style={{ maxWidth: '220px' }} />
        </div>
        <p className="text-muted mb-4">
          Acceso para personal de AquaChile con cuenta corporativa @{DOMINIO_CORPORATIVO}
        </p>

        <form onSubmit={handleSubmit} noValidate>
          <div className="mb-3">
            <label htmlFor="email" className="form-label">Correo</label>
            <div className="input-group">
              <span className="input-group-text"><i className="bi bi-envelope"></i></span>
              <input
                type="email"
                className={`form-control ${errores.email ? 'is-invalid' : ''}`}
                id="email"
                placeholder={`nombre@${DOMINIO_CORPORATIVO}`}
                autoComplete="username"
                aria-describedby="email-error"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
              />
              {errores.email && <div id="email-error" className="invalid-feedback">{errores.email}</div>}
            </div>
          </div>

          <div className="mb-3">
            <label htmlFor="password" className="form-label">Contraseña</label>
            <div className="input-group">
              <span className="input-group-text"><i className="bi bi-lock"></i></span>
              <input
                type="password"
                className={`form-control ${errores.password ? 'is-invalid' : ''}`}
                id="password"
                autoComplete="current-password"
                placeholder="Ingresa tu contraseña"
                aria-describedby="password-error"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
              />
              {errores.password && <div id="password-error" className="invalid-feedback">{errores.password}</div>}
            </div>
          </div>

          {error && <div className="alert alert-danger py-2">{error}</div>}

          <button type="submit" className="btn btn-dark w-100" disabled={enviando}>
            {enviando ? 'Ingresando...' : 'Ingresar'} <i className="bi bi-arrow-right"></i>
          </button>
        </form>

        <Link to="/acceso-corporativo" className="btn btn-outline-secondary w-100 mt-2">
          <i className="bi bi-building-lock" aria-hidden="true"></i> Acceso corporativo (simulación Entra ID)
        </Link>

        <div className="text-center mt-3">
          <Link to="/restablecer-password">¿Olvidaste tu contraseña o es tu primer ingreso?</Link>
        </div>
      </div>
    </div>
  );
}

export default Login;