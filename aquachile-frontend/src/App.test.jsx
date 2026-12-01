import { render, screen } from '@testing-library/react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import App from './App';

vi.mock('./services/portal', () => ({
  listarOfertasPublicas: vi.fn(async () => []),
  obtenerOfertaPublica: vi.fn(async () => ({})),
  postular: vi.fn(),
}));

describe('App', () => {
  beforeEach(() => {
    sessionStorage.clear();
    global.fetch = vi.fn(async () => ({ ok: true, status: 200, json: async () => ({ disponible: false }) }));
  });

  it('sin sesión la página de entrada es el portal de empleos', async () => {
    window.history.pushState({}, '', '/');
    render(<App />);
    expect(await screen.findByRole('heading', { name: 'Trabaja en AquaChile' })).toBeInTheDocument();
    expect(window.location.pathname).toBe('/empleos');
  });

  it('una ruta interna sin sesión lleva al login', async () => {
    window.history.pushState({}, '', '/solicitudes');
    render(<App />);
    expect(await screen.findByRole('button', { name: /ingresar|iniciar sesión/i })).toBeInTheDocument();
  });

  it('con sesión la página de entrada es el inicio del rol', async () => {
    sessionStorage.setItem('aquachile.sesion', JSON.stringify({
      token: 't', expiraEn: Date.now() + 60000, usuario: { id: 1, nombre: 'Ana Admin', rol: 'ADMINISTRADOR' },
    }));
    global.fetch = vi.fn(async () => ({ ok: true, status: 200, json: async () => ({}) }));
    window.history.pushState({}, '', '/');
    render(<App />);
    expect(await screen.findByText('Ana Admin')).toBeInTheDocument();
    expect(window.location.pathname).toBe('/dashboard');
  });

  it('las rutas desconocidas vuelven a la entrada', async () => {
    window.history.pushState({}, '', '/no-existe');
    render(<App />);
    expect(await screen.findByRole('heading', { name: 'Trabaja en AquaChile' })).toBeInTheDocument();
  });
});
