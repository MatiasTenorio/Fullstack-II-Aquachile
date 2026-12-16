import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import AccesoCorporativo from './AccesoCorporativo';
import { ApiError } from '../services/api';

const { auth, redirigir } = vi.hoisted(() => ({ auth: { loginCorporativo: vi.fn() }, redirigir: vi.fn() }));
vi.mock('../context/AuthContext', () => ({ useAuth: () => auth }));
vi.mock('../utils/navegador', () => ({ redirigir }));

function renderPagina() {
  return render(
    <MemoryRouter initialEntries={['/acceso-corporativo']}>
      <Routes>
        <Route path="/acceso-corporativo" element={<AccesoCorporativo />} />
        <Route path="/dashboard" element={<h1>Inicio</h1>} />
      </Routes>
    </MemoryRouter>
  );
}

describe('AccesoCorporativo', () => {
  beforeEach(() => {
    auth.loginCorporativo.mockReset();
    redirigir.mockReset();
  });

  it('aclara que es una simulación y valida la cuenta corporativa', async () => {
    const user = userEvent.setup();
    renderPagina();
    expect(screen.getByText('Simulación académica')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Continuar' }));
    expect(screen.getByText('Usa tu cuenta corporativa @aquachile.cl')).toBeInTheDocument();
    expect(screen.getByText('Ingresa tu contraseña')).toBeInTheDocument();
    expect(auth.loginCorporativo).not.toHaveBeenCalled();
  });

  it('recorre los pasos del flujo y entra al sistema', async () => {
    auth.loginCorporativo.mockImplementation(async (email, password, pasos) => {
      pasos(1); pasos(2); pasos(3);
      return { rol: 'ANALISTA_RECLUTAMIENTO' };
    });
    const user = userEvent.setup();
    renderPagina();
    await user.type(screen.getByLabelText('Cuenta corporativa'), 'analista@aquachile.cl');
    await user.type(screen.getByLabelText('Contraseña'), 'Aqua2026!');
    await user.click(screen.getByRole('button', { name: 'Continuar' }));
    expect(await screen.findByRole('heading', { name: 'Inicio' })).toBeInTheDocument();
    expect(auth.loginCorporativo).toHaveBeenCalledWith('analista@aquachile.cl', 'Aqua2026!', expect.any(Function));
  });

  it('lleva al evaluador a Google y muestra los errores', async () => {
    auth.loginCorporativo.mockResolvedValueOnce({ rol: 'PROFESIONAL_EVALUADOR', googleUrl: 'https://accounts.google.com/x' });
    auth.loginCorporativo.mockRejectedValueOnce(new ApiError(401, 'Credenciales invalidas'));
    auth.loginCorporativo.mockRejectedValueOnce(new Error('red'));
    const user = userEvent.setup();
    renderPagina();
    await user.type(screen.getByLabelText('Cuenta corporativa'), 'evaluador@aquachile.cl');
    await user.type(screen.getByLabelText('Contraseña'), 'x');
    await user.click(screen.getByRole('button', { name: 'Continuar' }));
    await vi.waitFor(() => expect(redirigir).toHaveBeenCalledWith('https://accounts.google.com/x'));
    await user.click(screen.getByRole('button', { name: 'Continuar' }));
    expect(await screen.findByText('Cuenta o contraseña incorrectas')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Continuar' }));
    expect(await screen.findByText('No se pudo completar el acceso corporativo.')).toBeInTheDocument();
  });
});
