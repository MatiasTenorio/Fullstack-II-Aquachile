import { act, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { AuthProvider, useAuth } from './AuthContext';
import { ApiError } from '../services/api';

const { servicios } = vi.hoisted(() => ({ servicios: { apiFetch: vi.fn(), descargarArchivo: vi.fn() } }));
vi.mock('../services/api', async (original) => ({ ...(await original()), ...servicios }));

let auth;
function Espia() {
  auth = useAuth();
  return <p>{auth.usuarioActual ? `Sesión de ${auth.usuarioActual.nombre}` : 'Sin sesión'}</p>;
}

const renderProveedor = () => render(<AuthProvider><Espia /></AuthProvider>);
const CLAVE = 'aquachile.sesion';

describe('AuthContext', () => {
  beforeEach(() => {
    sessionStorage.clear();
    servicios.apiFetch.mockReset();
    servicios.descargarArchivo.mockReset();
  });

  it('inicia sesión, guarda la sesión y la recupera al recargar', async () => {
    servicios.apiFetch.mockResolvedValue({ token: 't1', expiraEnSegundos: 3600, usuario: { nombre: 'Ana', rol: 'ANALISTA_RECLUTAMIENTO' } });
    renderProveedor();
    expect(screen.getByText('Sin sesión')).toBeInTheDocument();

    await act(() => auth.login('ana@aquachile.test', 'Clave2026!'));
    expect(servicios.apiFetch).toHaveBeenCalledWith('/auth/login', expect.objectContaining({ method: 'POST' }));
    expect(screen.getByText('Sesión de Ana')).toBeInTheDocument();
    expect(JSON.parse(sessionStorage.getItem(CLAVE)).token).toBe('t1');

    renderProveedor();
    expect(auth.token).toBe('t1');
    act(() => auth.logout());
    expect(sessionStorage.getItem(CLAVE)).toBeNull();
  });

  it('descarta una sesión vencida o dañada', () => {
    sessionStorage.setItem(CLAVE, JSON.stringify({ token: 't', usuario: { nombre: 'Ana' }, expiraEn: Date.now() - 1 }));
    renderProveedor();
    expect(screen.getByText('Sin sesión')).toBeInTheDocument();
    expect(sessionStorage.getItem(CLAVE)).toBeNull();

    sessionStorage.setItem(CLAVE, '{no es json');
    renderProveedor();
    expect(screen.getAllByText('Sin sesión').length).toBeGreaterThan(0);
  });

  it('agrega el token a las llamadas y cierra la sesión si el backend responde 401', async () => {
    sessionStorage.setItem(CLAVE, JSON.stringify({ token: 't9', usuario: { nombre: 'Eva' }, expiraEn: Date.now() + 60000 }));
    renderProveedor();
    servicios.apiFetch.mockResolvedValueOnce([1]);
    expect(await auth.api('/solicitudes')).toEqual([1]);
    expect(servicios.apiFetch).toHaveBeenCalledWith('/solicitudes', { token: 't9' });

    servicios.apiFetch.mockRejectedValueOnce(new ApiError(403, 'Prohibido'));
    await expect(auth.api('/usuarios')).rejects.toThrow('Prohibido');
    expect(screen.getByText('Sesión de Eva')).toBeInTheDocument();

    servicios.apiFetch.mockRejectedValueOnce(new ApiError(401, 'Vencida'));
    await act(async () => {
      await expect(auth.api('/solicitudes')).rejects.toThrow('Vencida');
    });
    expect(screen.getByText('Sin sesión')).toBeInTheDocument();
  });

  it('las descargas también usan el token y cierran la sesión con 401', async () => {
    sessionStorage.setItem(CLAVE, JSON.stringify({ token: 't2', usuario: { nombre: 'Eva' }, expiraEn: Date.now() + 60000 }));
    renderProveedor();
    servicios.descargarArchivo.mockResolvedValueOnce({ nombre: 'cv.pdf' });
    expect(await auth.descargar('/solicitudes/1/cv')).toEqual({ nombre: 'cv.pdf' });
    expect(servicios.descargarArchivo).toHaveBeenCalledWith('/solicitudes/1/cv', { token: 't2' });

    servicios.descargarArchivo.mockRejectedValueOnce(new Error('red'));
    await expect(auth.descargar('/x')).rejects.toThrow('red');
    servicios.descargarArchivo.mockRejectedValueOnce(new ApiError(401, 'Vencida'));
    await act(async () => {
      await expect(auth.descargar('/x')).rejects.toThrow('Vencida');
    });
    expect(screen.getByText('Sin sesión')).toBeInTheDocument();
  });

  it('funciona aunque el navegador no permita guardar la sesión', async () => {
    const guardar = vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => { throw new Error('bloqueado'); });
    servicios.apiFetch.mockResolvedValue({ token: 't', expiraEnSegundos: 60, usuario: { nombre: 'Leo' } });
    renderProveedor();
    await act(() => auth.login('leo@aquachile.test', 'x'));
    expect(screen.getByText('Sesión de Leo')).toBeInTheDocument();
    guardar.mockRestore();
    await userEvent.setup();
  });

  it('al evaluador sin Google conectado le entrega la dirección para autorizarlo', async () => {
    servicios.apiFetch.mockImplementation(async (ruta) => {
      if (ruta === '/auth/login') return { token: 't2', expiraEnSegundos: 3600, usuario: { nombre: 'Eva', rol: 'PROFESIONAL_EVALUADOR' } };
      if (ruta === '/google/calendar/estado') return { habilitado: true, conectado: false };
      if (ruta === '/google/calendar/autorizacion') return { url: 'https://accounts.google.com/x' };
      return null;
    });
    renderProveedor();
    let usuario;
    await act(async () => { usuario = await auth.login('eva@aquachile.cl', 'Clave2026!'); });
    expect(usuario.googleUrl).toBe('https://accounts.google.com/x');
    expect(servicios.apiFetch).toHaveBeenCalledWith('/google/calendar/autorizacion', { method: 'POST', token: 't2' });
  });

  it('no pide Google si ya está conectado o si Google no responde', async () => {
    servicios.apiFetch.mockImplementation(async (ruta) => {
      if (ruta === '/auth/login') return { token: 't3', expiraEnSegundos: 3600, usuario: { nombre: 'Eva', rol: 'PROFESIONAL_EVALUADOR' } };
      if (ruta === '/google/calendar/estado') return { habilitado: true, conectado: true };
      return null;
    });
    renderProveedor();
    let usuario;
    await act(async () => { usuario = await auth.login('eva@aquachile.cl', 'Clave2026!'); });
    expect(usuario.googleUrl).toBeUndefined();

    servicios.apiFetch.mockImplementation(async (ruta) => {
      if (ruta === '/auth/login') return { token: 't4', expiraEnSegundos: 3600, usuario: { nombre: 'Eva', rol: 'PROFESIONAL_EVALUADOR' } };
      throw new ApiError(503, 'Google no disponible');
    });
    await act(async () => { usuario = await auth.login('eva@aquachile.cl', 'Clave2026!'); });
    expect(usuario).toEqual({ nombre: 'Eva', rol: 'PROFESIONAL_EVALUADOR' });
  });

  it('acceso corporativo simulado: canjea el código por la sesión e informa cada paso', async () => {
    servicios.apiFetch.mockImplementation(async (ruta) => {
      if (ruta === '/auth/entra-simulado/autorizar') return { codigo: 'c1' };
      if (ruta === '/auth/entra-simulado/token') return { token: 't5', expiraEnSegundos: 3600, usuario: { nombre: 'Ana', rol: 'ANALISTA_RECLUTAMIENTO' } };
      return null;
    });
    const pasos = vi.fn();
    renderProveedor();
    await act(() => auth.loginCorporativo('ana@aquachile.cl', 'Clave2026!', pasos));
    expect(pasos.mock.calls.map(([n]) => n)).toEqual([1, 2, 3]);
    expect(servicios.apiFetch).toHaveBeenCalledWith('/auth/entra-simulado/token', expect.objectContaining({ body: JSON.stringify({ codigo: 'c1' }) }));
    expect(screen.getByText('Sesión de Ana')).toBeInTheDocument();
    await act(() => auth.loginCorporativo('ana@aquachile.cl', 'Clave2026!'));
  });
});
