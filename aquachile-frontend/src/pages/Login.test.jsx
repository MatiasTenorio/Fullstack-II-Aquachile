import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Routes, Route } from 'react-router-dom';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import Login from './Login';

const { login } = vi.hoisted(() => ({ login: vi.fn() }));
vi.mock('../context/AuthContext', () => ({ useAuth: () => ({ login }) }));
const { redirigir } = vi.hoisted(() => ({ redirigir: vi.fn() }));
vi.mock('../utils/navegador', () => ({ redirigir }));

function renderWithRouter() {
  return render(
    <MemoryRouter initialEntries={['/login']}>
      <Routes>
        <Route path="/login" element={<Login />} />
        <Route path="/dashboard" element={<h1>Inicio</h1>} />
      </Routes>
    </MemoryRouter>
  );
}

describe('Login', () => {
  beforeEach(() => {
    login.mockReset();
    redirigir.mockReset();
  });

  it('muestra los campos y el botón de ingreso', () => {
    // Login
    // Aparecen correo, contraseña y botón Ingresar
    renderWithRouter();
    expect(screen.getByLabelText('Correo')).toBeInTheDocument();
    expect(screen.getByLabelText('Contraseña')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /ingresar/i })).toBeInTheDocument();
  });

  it('avisa junto a cada campo si faltan datos', async () => {
    // Login
    // Muestra un mensaje bajo el correo y otro bajo la contraseña, y no llama al login
    const user = userEvent.setup();
    renderWithRouter();
    await user.click(screen.getByRole('button', { name: /ingresar/i }));
    expect(screen.getByText('Ingresa tu correo corporativo')).toBeInTheDocument();
    expect(screen.getByText('Ingresa tu contraseña')).toBeInTheDocument();
    expect(screen.getByLabelText('Correo')).toHaveClass('is-invalid');
    expect(login).not.toHaveBeenCalled();
  });

  it('solo acepta correos del dominio corporativo', async () => {
    // Login
    // Un correo que no es @aquachile.cl no llega al backend
    const user = userEvent.setup();
    renderWithRouter();
    await user.type(screen.getByLabelText('Correo'), 'persona@gmail.com');
    await user.type(screen.getByLabelText('Contraseña'), 'clave');
    await user.click(screen.getByRole('button', { name: /ingresar/i }));
    expect(screen.getByText('Usa tu correo corporativo @aquachile.cl')).toBeInTheDocument();
    expect(login).not.toHaveBeenCalled();
  });

  it('lleva al evaluador a Google si debe autorizar su calendario', async () => {
    // Login
    // Si el login devuelve googleUrl, el navegador va a Google en vez del dashboard
    login.mockResolvedValue({ rol: 'PROFESIONAL_EVALUADOR', googleUrl: 'https://accounts.google.com/o/oauth2/v2/auth?x=1' });
    const user = userEvent.setup();
    renderWithRouter();
    await user.type(screen.getByLabelText('Correo'), 'evaluador@aquachile.cl');
    await user.type(screen.getByLabelText('Contraseña'), 'Aqua2026!');
    await user.click(screen.getByRole('button', { name: /ingresar/i }));
    await vi.waitFor(() => expect(redirigir).toHaveBeenCalledWith('https://accounts.google.com/o/oauth2/v2/auth?x=1'));
    expect(screen.queryByRole('heading', { name: 'Inicio' })).not.toBeInTheDocument();
  });

  it('muestra el error del backend', async () => {
    // Login
    // 401 = credenciales incorrectas; otro error muestra su mensaje
    const { ApiError } = await import('../services/api');
    login.mockRejectedValueOnce(new ApiError(401, 'Credenciales invalidas'));
    login.mockRejectedValueOnce(new ApiError(403, 'El acceso interno es solo para cuentas corporativas @aquachile.cl'));
    const user = userEvent.setup();
    renderWithRouter();
    await user.type(screen.getByLabelText('Correo'), 'analista@aquachile.cl');
    await user.type(screen.getByLabelText('Contraseña'), 'mala');
    await user.click(screen.getByRole('button', { name: /ingresar/i }));
    expect(await screen.findByText('Correo o contraseña incorrectos')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /ingresar/i }));
    expect(await screen.findByText(/solo para cuentas corporativas/)).toBeInTheDocument();
  });

  it('inicia sesión y navega al dashboard', async () => {
    // Login
    // Llama a login con los datos y navega a /dashboard
    login.mockResolvedValue({});
    const user = userEvent.setup();
    renderWithRouter();
    await user.type(screen.getByLabelText('Correo'), 'analista@aquachile.cl');
    await user.type(screen.getByLabelText('Contraseña'), 'Aqua2026!');
    await user.click(screen.getByRole('button', { name: /ingresar/i }));
    expect(login).toHaveBeenCalledWith('analista@aquachile.cl', 'Aqua2026!');
    expect(await screen.findByRole('heading', { name: 'Inicio' })).toBeInTheDocument();
  });
});
