import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import PortalLayout from './PortalLayout';
import PortalOfertas from './PortalOfertas';
import DetalleOferta from './DetalleOferta';
import PostularOferta from './PostularOferta';
import { ApiError } from '../../services/api';

const { portal } = vi.hoisted(() => ({
  portal: { listarOfertasPublicas: vi.fn(), obtenerOfertaPublica: vi.fn(), postular: vi.fn() },
}));
vi.mock('../../services/portal', () => portal);

const oferta = {
  id: 1, cargo: 'Operador Sala Control', familiaCargo: 'Operaciones', ubicacion: 'Puerto Montt',
  modalidad: 'PRESENCIAL', cupos: 2, descripcion: 'Controlar procesos de planta.',
  funciones: 'Monitorear equipos\nRegistrar turnos', requisitos: 'Técnico de nivel superior', beneficios: 'Casino\nBono',
  sueldoMin: 950000, sueldoMax: 1150000, fechaPublicacion: new Date().toISOString(),
};

function renderEn(ruta) {
  return render(
    <MemoryRouter initialEntries={[ruta]}>
      <Routes>
        <Route element={<PortalLayout />}>
          <Route path="/empleos" element={<PortalOfertas />} />
          <Route path="/empleos/:id" element={<DetalleOferta />} />
          <Route path="/empleos/:id/postular" element={<PostularOferta />} />
        </Route>
      </Routes>
    </MemoryRouter>
  );
}

describe('Portal público de empleos', () => {
  beforeEach(() => {
    Object.values(portal).forEach((f) => f.mockReset());
    portal.listarOfertasPublicas.mockResolvedValue([oferta]);
    portal.obtenerOfertaPublica.mockResolvedValue(oferta);
  });

  it('lista las ofertas publicadas con su sueldo y el acceso interno', async () => {
    renderEn('/empleos');
    expect(await screen.findByText('Operador Sala Control')).toBeInTheDocument();
    expect(screen.getByText('1 oferta disponible')).toBeInTheDocument();
    expect(screen.getByText(/950\.000/)).toBeInTheDocument();
    expect(screen.getByText('Publicada hoy')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /acceso interno/i })).toHaveAttribute('href', '/login');
    expect(screen.getByRole('link', { name: /operador sala control/i })).toHaveAttribute('href', '/empleos/1');
  });

  it('filtra por área y modalidad, y permite limpiar los filtros', async () => {
    const user = userEvent.setup();
    renderEn('/empleos');
    await screen.findByText('Operador Sala Control');
    await user.selectOptions(screen.getByLabelText('Filtrar por modalidad'), 'REMOTA');
    expect(portal.listarOfertasPublicas).toHaveBeenLastCalledWith({ busqueda: '', familiaCargo: '', modalidad: 'REMOTA', ubicacion: '' });
    await user.click(screen.getByRole('button', { name: 'Limpiar filtros' }));
    expect(screen.getByLabelText('Filtrar por modalidad')).toHaveValue('');
  });

  it('busca por texto después de dejar de escribir', async () => {
    const user = userEvent.setup();
    renderEn('/empleos');
    await screen.findByText('Operador Sala Control');
    portal.listarOfertasPublicas.mockResolvedValue([]);
    await user.type(screen.getByLabelText('Buscar ofertas'), 'buzo');
    expect(await screen.findByText('No hay ofertas que coincidan con tu búsqueda.')).toBeInTheDocument();
    expect(portal.listarOfertasPublicas).toHaveBeenLastCalledWith({ busqueda: 'buzo', familiaCargo: '', modalidad: '', ubicacion: '' });
  });

  it('filtra por ubicación y muestra vacantes y fecha límite', async () => {
    portal.listarOfertasPublicas.mockResolvedValue([{ id: 9, cargo: 'Gruero', familiaCargo: 'Operario Calificado', ubicacion: 'Calbuco',
      modalidad: 'PRESENCIAL', cupos: 2, sueldoMin: 900000, sueldoMax: null, fechaPublicacion: '2026-12-10T10:00:00Z', fechaCierre: '2026-12-31' }]);
    const user = userEvent.setup();
    renderEn('/empleos');
    expect(await screen.findByText('2 vacantes')).toBeInTheDocument();
    expect(screen.getByText(/Postula hasta el/)).toBeInTheDocument();
    await user.type(screen.getByLabelText('Filtrar por ubicación'), 'Calbuco');
    await vi.waitFor(() => expect(portal.listarOfertasPublicas).toHaveBeenLastCalledWith(
      { busqueda: '', familiaCargo: '', modalidad: '', ubicacion: 'Calbuco' }));
  });

  it('avisa cuando no hay ofertas o el servidor falla', async () => {
    portal.listarOfertasPublicas.mockResolvedValueOnce([]);
    const { unmount } = renderEn('/empleos');
    expect(await screen.findByText('Por ahora no hay ofertas publicadas.')).toBeInTheDocument();
    unmount();
    portal.listarOfertasPublicas.mockRejectedValueOnce(new Error('red'));
    renderEn('/empleos');
    expect(await screen.findByText('No se pudieron cargar las ofertas.')).toBeInTheDocument();
  });

  it('muestra el detalle con sus listas y el botón para postular', async () => {
    renderEn('/empleos/1');
    expect(await screen.findByRole('heading', { name: 'Operador Sala Control' })).toBeInTheDocument();
    expect(screen.getByText('Monitorear equipos')).toBeInTheDocument();
    expect(screen.getByText('Bono')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Postular a esta oferta' })).toHaveAttribute('href', '/empleos/1/postular');
  });

  it('avisa si la oferta ya no está disponible', async () => {
    portal.obtenerOfertaPublica.mockRejectedValue(new ApiError(404, 'La oferta no existe o ya no está publicada'));
    renderEn('/empleos/9');
    expect(await screen.findByText('La oferta no existe o ya no está publicada')).toBeInTheDocument();
  });

  it('valida el formulario de postulación antes de enviarlo', async () => {
    const user = userEvent.setup();
    renderEn('/empleos/1/postular');
    await screen.findByText(/Operador Sala Control · Puerto Montt/);
    await user.type(screen.getByLabelText(/correo electrónico/i), 'malo');
    await user.type(screen.getByLabelText(/teléfono/i), '12');
    await user.upload(screen.getByLabelText(/^cv/i), new File(['x'], 'foto.png', { type: 'image/png' }));
    await user.click(screen.getByRole('button', { name: 'Enviar postulación' }));
    expect(screen.getByText('Escribe tu nombre completo')).toBeInTheDocument();
    expect(screen.getByText(/ingresa un correo válido/i)).toBeInTheDocument();
    expect(screen.getByText(/ingresa un teléfono válido/i)).toBeInTheDocument();
    expect(screen.getByText('Debes aceptar el uso de tus datos para postular')).toBeInTheDocument();
    expect(portal.postular).not.toHaveBeenCalled();
  });

  it('rechaza un CV de más de 5 MB', async () => {
    const user = userEvent.setup();
    renderEn('/empleos/1/postular');
    await screen.findByText(/Operador Sala Control · Puerto Montt/);
    const grande = new File(['x'], 'cv.pdf', { type: 'application/pdf' });
    Object.defineProperty(grande, 'size', { value: 6 * 1024 * 1024 });
    await user.upload(screen.getByLabelText(/^cv/i), grande);
    await user.click(screen.getByRole('button', { name: 'Enviar postulación' }));
    expect(screen.getByText('El CV no puede superar los 5 MB')).toBeInTheDocument();
  });

  async function completar(user) {
    await screen.findByText(/Operador Sala Control · Puerto Montt/);
    await user.type(screen.getByLabelText(/nombre completo/i), 'Camila Rojas');
    await user.type(screen.getByLabelText(/correo electrónico/i), 'camila@correo.test');
    await user.type(screen.getByLabelText(/teléfono/i), '+56 9 1234 5678');
    await user.upload(screen.getByLabelText(/^cv/i), new File(['%PDF'], 'cv.pdf', { type: 'application/pdf' }));
    await user.click(screen.getByLabelText(/acepto que aquachile/i));
    await user.click(screen.getByRole('button', { name: 'Enviar postulación' }));
  }

  it('envía la postulación y muestra el número asignado', async () => {
    const user = userEvent.setup();
    portal.postular.mockResolvedValue({ id: 15, mensaje: 'Recibimos tu postulación.' });
    renderEn('/empleos/1/postular');
    await completar(user);
    expect(await screen.findByText('¡Postulación enviada!')).toBeInTheDocument();
    expect(screen.getByText('15')).toBeInTheDocument();
    const [id, formulario] = portal.postular.mock.calls[0];
    expect(id).toBe('1');
    expect(formulario.get('correo')).toBe('camila@correo.test');
    expect(formulario.get('aceptaTerminos')).toBe('true');
    expect(formulario.get('cv').name).toBe('cv.pdf');
  });

  it('muestra los errores del servidor', async () => {
    const user = userEvent.setup();
    portal.postular.mockRejectedValueOnce(new ApiError(409, 'Ya postulaste a esta oferta con este correo'));
    renderEn('/empleos/1/postular');
    await completar(user);
    expect(await screen.findByText('Ya postulaste a esta oferta con este correo')).toBeInTheDocument();
  });

  it('marca los campos que el servidor rechaza', async () => {
    const user = userEvent.setup();
    portal.postular.mockRejectedValueOnce(new ApiError(400, 'Datos inválidos', { correo: 'Correo no válido' }));
    renderEn('/empleos/1/postular');
    await completar(user);
    expect(await screen.findByText('Correo no válido')).toBeInTheDocument();
  });
});
