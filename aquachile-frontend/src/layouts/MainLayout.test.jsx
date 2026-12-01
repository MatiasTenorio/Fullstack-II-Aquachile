import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import MainLayout from './MainLayout';

const { auth } = vi.hoisted(() => ({ auth: { usuarioActual: null, logout: vi.fn(), api: vi.fn(async () => ({ disponible: false })) } }));
vi.mock('../context/AuthContext', () => ({ useAuth: () => auth }));

function renderLayout() {
  return render(
    <MemoryRouter initialEntries={['/dashboard']}>
      <Routes>
        <Route element={<MainLayout />}>
          <Route path="/dashboard" element={<p>Contenido del inicio</p>} />
        </Route>
        <Route path="/login" element={<p>Pantalla de login</p>} />
      </Routes>
    </MemoryRouter>
  );
}

describe('MainLayout', () => {
  beforeEach(() => auth.logout.mockClear());

  it.each([
    ['ANALISTA_RECLUTAMIENTO', ['Solicitudes', 'Nueva solicitud', 'Candidatos', 'Postulaciones', 'Ofertas laborales', 'Calendario'], 'Usuarios'],
    ['PROFESIONAL_EVALUADOR', ['Mis solicitudes', 'Calendario'], 'Candidatos'],
    ['ADMINISTRADOR', ['Usuarios', 'Ofertas laborales', 'Historial de acciones'], 'Calendario'],
  ])('muestra el menú del rol %s', (rol, visibles, oculto) => {
    auth.usuarioActual = { nombre: 'Persona Prueba', rol };
    renderLayout();
    visibles.forEach((texto) => expect(screen.getByRole('link', { name: texto })).toBeInTheDocument());
    expect(screen.queryByRole('link', { name: oculto })).not.toBeInTheDocument();
    expect(screen.getByText('Contenido del inicio')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Inicio' })).toHaveClass('activo');
  });

  it('cierra la sesión y vuelve al login', async () => {
    const user = userEvent.setup();
    auth.usuarioActual = { nombre: 'Persona Prueba', rol: 'PROFESIONAL_EVALUADOR' };
    renderLayout();
    expect(screen.getByText('Profesional Evaluador')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /cerrar sesión/i }));
    expect(auth.logout).toHaveBeenCalled();
    expect(screen.getByText('Pantalla de login')).toBeInTheDocument();
  });

  it('sin rol conocido no muestra opciones', () => {
    auth.usuarioActual = { nombre: 'X', rol: 'OTRO' };
    renderLayout();
    expect(screen.getByText('OTRO')).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Calendario' })).not.toBeInTheDocument();
  });
});
