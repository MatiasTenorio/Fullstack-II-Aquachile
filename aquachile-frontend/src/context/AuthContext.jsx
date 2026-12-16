import { createContext, useCallback, useContext, useMemo, useState } from 'react';
import { ApiError, apiFetch, descargarArchivo } from '../services/api';

const AuthContext = createContext(null);
const CLAVE_SESION = 'aquachile.sesion';

// La sesión vive en sessionStorage: sobrevive a recargar la página, pero se pierde al cerrar la pestaña.
function leerSesion() {
  try {
    const bruto = sessionStorage.getItem(CLAVE_SESION);
    if (!bruto) return null;
    const sesion = JSON.parse(bruto);
    if (!sesion?.token || !sesion?.usuario || sesion.expiraEn <= Date.now()) {
      sessionStorage.removeItem(CLAVE_SESION);
      return null;
    }
    return sesion;
  } catch {
    return null;
  }
}

function guardarSesion(sesion) {
  try {
    if (sesion) sessionStorage.setItem(CLAVE_SESION, JSON.stringify(sesion));
    else sessionStorage.removeItem(CLAVE_SESION);
  } catch {
    // sin almacenamiento disponible: la sesión dura solo mientras la página siga abierta
  }
}

export function AuthProvider({ children }) {
  const [sesion, setSesion] = useState(leerSesion);

  // Guarda la sesión recibida del backend y, si es evaluador, revisa su conexión con Google Calendar.
  const iniciarSesion = useCallback(async (respuesta) => {
    const nueva = {
      token: respuesta.token,
      usuario: respuesta.usuario,
      expiraEn: Date.now() + respuesta.expiraEnSegundos * 1000,
    };
    guardarSesion(nueva);
    setSesion(nueva);
    // El evaluador necesita Google Calendar para agendar con Meet: si no lo ha conectado o el permiso
    // venció, se devuelve la dirección de Google para autorizarlo antes de entrar.
    if (respuesta.usuario?.rol === 'PROFESIONAL_EVALUADOR') {
      try {
        const estado = await apiFetch('/google/calendar/estado', { token: respuesta.token });
        if (estado?.habilitado && !estado.conectado) {
          const { url } = await apiFetch('/google/calendar/autorizacion', { method: 'POST', token: respuesta.token });
          if (url) return { ...respuesta.usuario, googleUrl: url };
        }
      } catch {
        // Si Google no responde, se entra igual; se volverá a pedir en el próximo inicio de sesión
      }
    }
    return respuesta.usuario;
  }, []);

  // Lanza ApiError si las credenciales son incorrectas o el servidor no responde.
  const login = useCallback(async (email, password) => {
    const respuesta = await apiFetch('/auth/login', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ email, password }),
    });
    return iniciarSesion(respuesta);
  }, [iniciarSesion]);

  // Simulación del acceso corporativo con Microsoft Entra ID (flujo OpenID Connect con código).
  // pasos(n) informa el avance: 1 = autenticando, 2 = código recibido, 3 = sesión emitida.
  const loginCorporativo = useCallback(async (email, password, pasos = () => {}) => {
    pasos(1);
    const { codigo } = await apiFetch('/auth/entra-simulado/autorizar', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ email, password }),
    });
    pasos(2);
    const respuesta = await apiFetch('/auth/entra-simulado/token', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ codigo }),
    });
    pasos(3);
    return iniciarSesion(respuesta);
  }, [iniciarSesion]);

  const logout = useCallback(() => {
    guardarSesion(null);
    setSesion(null);
  }, []);

  const token = sesion?.token ?? null;

  // Llamadas al backend con el token puesto. Si el backend responde 401 (token vencido), cierra la sesión.
  const api = useCallback(
    async (ruta, opciones = {}) => {
      try {
        return await apiFetch(ruta, { ...opciones, token });
      } catch (error) {
        if (error instanceof ApiError && error.status === 401) logout();
        throw error;
      }
    },
    [token, logout]
  );

  const descargar = useCallback(
    async (ruta) => {
      try {
        return await descargarArchivo(ruta, { token });
      } catch (error) {
        if (error instanceof ApiError && error.status === 401) logout();
        throw error;
      }
    },
    [token, logout]
  );

  const valor = useMemo(
    () => ({ usuarioActual: sesion?.usuario ?? null, token, login, loginCorporativo, logout, api, descargar }),
    [sesion, token, login, loginCorporativo, logout, api, descargar]
  );

  return <AuthContext.Provider value={valor}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  return useContext(AuthContext);
}
