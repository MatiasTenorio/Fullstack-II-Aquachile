import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import OfertasAdmin from './OfertasAdmin';
import OfertaForm from './OfertaForm';
import { ApiError } from '../../services/api';
import { FAMILIAS_CARGO } from '../../data/catalogos';

const { auth } = vi.hoisted(() => ({ auth: { api: vi.fn(), usuarioActual: { rol: 'ANALISTA_RECLUTAMIENTO' } } }));
vi.mock('../../context/AuthContext', () => ({ useAuth: () => auth }));

const ofertas = [
  { id: 1, cargo: 'Operador Sala Control', familiaCargo: 'Operaciones', ubicacion: 'Puerto Montt', modalidad: 'PRESENCIAL',
    cupos: 2, sueldoMin: 950000, sueldoMax: 1150000, estado: 'PUBLICADA', fechaPublicacion: '2026-11-28T10:00:00Z', postulaciones: 3 },
  { id: 3, cargo: 'Jefe de SSO', familiaCargo: 'Seguridad', ubicacion: 'Castro', modalidad: 'HIBRIDA',
    cupos: 1, sueldoMin: 2200000, sueldoMax: null, estado: 'BORRADOR', fechaPublicacion: null, postulaciones: 0 },
];

function renderEn(ruta) {
  return render(
    <MemoryRouter initialEntries={[ruta]}>
      <Routes>
        <Route path="/ofertas" element={<OfertasAdmin />} />
        <Route path="/ofertas/nueva" element={<OfertaForm />} />
        <Route path="/ofertas/:id/editar" element={<OfertaForm />} />
      </Routes>
    </MemoryRouter>
  );
}

const fila = (texto) => screen.getByText(texto).closest('tr');

describe('Administración de ofertas', () => {
  beforeEach(() => {
    auth.usuarioActual = { rol: 'ANALISTA_RECLUTAMIENTO' };
    auth.api.mockReset();
    auth.api.mockImplementation(async (ruta, opciones) => {
      if (opciones?.method === 'PATCH') return { ...ofertas[1], estado: 'PUBLICADA', fechaPublicacion: '2026-11-30T10:00:00Z' };
      if (opciones?.method) return {};
      if (ruta === '/ofertas/3') return { ...ofertas[1], descripcion: 'D', funciones: 'F', requisitos: 'R', beneficios: 'B' };
      return ofertas;
    });
  });

  it('lista las ofertas con su estado y el enlace a sus postulaciones', async () => {
    renderEn('/ofertas');
    expect(await screen.findByText('Operador Sala Control')).toBeInTheDocument();
    expect(within(fila('Operador Sala Control')).getByText('Publicada')).toBeInTheDocument();
    expect(within(fila('Jefe de SSO')).getByText('Borrador')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: '3' })).toHaveAttribute('href', '/postulaciones?oferta=1');
    // Solo se puede eliminar la oferta sin postulaciones
    expect(screen.queryByRole('button', { name: 'Eliminar Operador Sala Control' })).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Eliminar Jefe de SSO' })).toBeInTheDocument();
  });

  it('el administrador ve el número de postulaciones sin enlace', async () => {
    auth.usuarioActual = { rol: 'ADMINISTRADOR' };
    renderEn('/ofertas');
    await screen.findByText('Operador Sala Control');
    expect(screen.queryByRole('link', { name: '3' })).not.toBeInTheDocument();
  });

  it('filtra por texto y por estado', async () => {
    const user = userEvent.setup();
    renderEn('/ofertas');
    await screen.findByText('Operador Sala Control');
    await user.type(screen.getByLabelText('Buscar ofertas'), 'castro');
    expect(screen.queryByText('Operador Sala Control')).not.toBeInTheDocument();
    await user.selectOptions(screen.getByLabelText('Filtrar por estado'), 'BORRADOR');
    expect(auth.api).toHaveBeenLastCalledWith('/ofertas?estado=BORRADOR');
  });

  it('publica un borrador', async () => {
    const user = userEvent.setup();
    renderEn('/ofertas');
    await screen.findByText('Jefe de SSO');
    await user.click(within(fila('Jefe de SSO')).getByRole('button', { name: 'Publicar' }));
    expect(auth.api).toHaveBeenCalledWith('/ofertas/3/publicacion', expect.objectContaining({ method: 'PATCH', body: JSON.stringify({ publicada: true }) }));
    expect(await screen.findByText('"Jefe de SSO" quedó publicada en el portal.')).toBeInTheDocument();
  });

  it('muestra el error al retirar una oferta', async () => {
    const user = userEvent.setup();
    auth.api.mockImplementation(async (ruta, opciones) => {
      if (opciones?.method === 'PATCH') throw new ApiError(409, 'La oferta no está publicada');
      return ofertas;
    });
    renderEn('/ofertas');
    await screen.findByText('Operador Sala Control');
    await user.click(within(fila('Operador Sala Control')).getByRole('button', { name: 'Retirar' }));
    expect(await screen.findByText('La oferta no está publicada')).toBeInTheDocument();
  });

  it('elimina una oferta después de confirmar', async () => {
    const user = userEvent.setup();
    vi.spyOn(window, 'confirm').mockReturnValueOnce(false).mockReturnValueOnce(true);
    renderEn('/ofertas');
    await screen.findByText('Jefe de SSO');
    await user.click(screen.getByRole('button', { name: 'Eliminar Jefe de SSO' }));
    expect(auth.api).not.toHaveBeenCalledWith('/ofertas/3', { method: 'DELETE' });
    await user.click(screen.getByRole('button', { name: 'Eliminar Jefe de SSO' }));
    expect(auth.api).toHaveBeenCalledWith('/ofertas/3', { method: 'DELETE' });
    expect(await screen.findByText('Se eliminó la oferta "Jefe de SSO".')).toBeInTheDocument();
    expect(screen.queryByText('Castro')).not.toBeInTheDocument();
  });

  it('cierra una oferta indicando el motivo', async () => {
    const user = userEvent.setup();
    auth.api.mockImplementation(async (ruta, opciones) => {
      if (ruta === '/ofertas/1/cierre') {
        return { ...ofertas[0], estado: 'CERRADA', motivoCierreEtiqueta: 'Se completaron los cupos', comentarioCierre: 'Vacantes cubiertas' };
      }
      if (opciones?.method) return {};
      return ofertas;
    });
    renderEn('/ofertas');
    await screen.findByText('Operador Sala Control');
    expect(within(fila('Jefe de SSO')).queryByRole('button', { name: 'Cerrar' })).not.toBeInTheDocument();
    await user.click(within(fila('Operador Sala Control')).getByRole('button', { name: 'Cerrar' }));
    await user.click(screen.getByRole('button', { name: 'Cerrar oferta' }));
    expect(screen.getByText('Elige el motivo del cierre')).toBeInTheDocument();
    await user.selectOptions(screen.getByLabelText('Motivo del cierre'), 'SIN_CUPOS');
    await user.type(screen.getByLabelText('Comentario (opcional)'), 'Vacantes cubiertas');
    await user.click(screen.getByRole('button', { name: 'Cerrar oferta' }));
    expect(auth.api).toHaveBeenCalledWith('/ofertas/1/cierre', expect.objectContaining({
      method: 'PATCH', body: JSON.stringify({ motivo: 'SIN_CUPOS', comentario: 'Vacantes cubiertas' }),
    }));
    expect(await screen.findByText(/ya no recibe postulaciones/)).toBeInTheDocument();
    expect(screen.getByText('Se completaron los cupos: Vacantes cubiertas')).toBeInTheDocument();
    expect(within(fila('Operador Sala Control')).queryByRole('link', { name: 'Editar' })).not.toBeInTheDocument();
  });

  it('informa el error al cerrar y permite volver', async () => {
    const user = userEvent.setup();
    auth.api.mockImplementation(async (ruta, opciones) => {
      if (ruta === '/ofertas/1/cierre') throw new ApiError(409, 'La oferta ya está cerrada');
      if (opciones?.method) return {};
      return ofertas;
    });
    renderEn('/ofertas');
    await screen.findByText('Operador Sala Control');
    await user.click(within(fila('Operador Sala Control')).getByRole('button', { name: 'Cerrar' }));
    await user.selectOptions(screen.getByLabelText('Motivo del cierre'), 'DECISION_ADMINISTRATIVA');
    await user.click(screen.getByRole('button', { name: 'Cerrar oferta' }));
    expect(await screen.findByText('La oferta ya está cerrada')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Volver' }));
    expect(screen.queryByLabelText('Motivo del cierre')).not.toBeInTheDocument();
  });

  it('avisa si no se pueden cargar las ofertas', async () => {
    auth.api.mockRejectedValue(new Error('red'));
    renderEn('/ofertas');
    expect(await screen.findByText('No se pudieron cargar las ofertas.')).toBeInTheDocument();
  });

  it('valida los campos obligatorios de una oferta nueva', async () => {
    const user = userEvent.setup();
    renderEn('/ofertas/nueva');
    await user.clear(screen.getByLabelText(/cupos/i));
    await user.type(screen.getByLabelText(/sueldo bruto mínimo/i), '1000000');
    await user.type(screen.getByLabelText(/sueldo bruto máximo/i), '500000');
    await user.click(screen.getByRole('button', { name: 'Crear oferta' }));
    expect(screen.getByText('Selecciona el área')).toBeInTheDocument();
    expect(screen.getByText('Debe haber al menos 1 cupo')).toBeInTheDocument();
    expect(screen.getByText('No puede ser menor que el mínimo')).toBeInTheDocument();
    expect(auth.api).not.toHaveBeenCalled();
  });

  it('crea una oferta con el cargo que depende del área', async () => {
    const user = userEvent.setup();
    renderEn('/ofertas/nueva');
    expect(screen.getByLabelText(/^cargo/i)).toBeDisabled();
    await user.selectOptions(screen.getByLabelText(/área/i), FAMILIAS_CARGO[0]);
    const cargo = screen.getByLabelText(/^cargo/i);
    await user.selectOptions(cargo, within(cargo).getAllByRole('option')[1]);
    await user.type(screen.getByLabelText(/ubicación/i), 'Puerto Montt');
    await user.selectOptions(screen.getByLabelText(/modalidad/i), 'REMOTA');
    await user.type(screen.getByLabelText(/sueldo bruto mínimo/i), '900000');
    await user.type(screen.getByLabelText(/descripción/i), 'Descripción');
    await user.type(screen.getByLabelText(/funciones/i), 'Función');
    await user.type(screen.getByLabelText(/requisitos/i), 'Requisito');
    await user.type(screen.getByLabelText(/beneficios/i), 'Beneficio');
    await user.click(screen.getByRole('button', { name: 'Crear oferta' }));
    const [ruta, opciones] = auth.api.mock.calls[0];
    expect(ruta).toBe('/ofertas');
    const cuerpo = JSON.parse(opciones.body);
    expect(cuerpo).toMatchObject({ familiaCargo: FAMILIAS_CARGO[0], modalidad: 'REMOTA', cupos: 1, sueldoMin: 900000, sueldoMax: null });
    expect(cuerpo.cargo).not.toBe('');
    expect(await screen.findByText('Operador Sala Control')).toBeInTheDocument(); // volvió al listado
  });

  it('edita una oferta existente y muestra los errores del servidor', async () => {
    const user = userEvent.setup();
    renderEn('/ofertas/3/editar');
    expect(await screen.findByDisplayValue('Castro')).toBeInTheDocument();
    auth.api.mockRejectedValueOnce(new ApiError(400, 'Datos inválidos', { ubicacion: 'Ubicación muy larga' }));
    await user.click(screen.getByRole('button', { name: 'Guardar cambios' }));
    expect(auth.api).toHaveBeenCalledWith('/ofertas/3', expect.objectContaining({ method: 'PUT' }));
    expect(await screen.findByText('Ubicación muy larga')).toBeInTheDocument();
    auth.api.mockRejectedValueOnce(new ApiError(409, 'El cargo no pertenece al área'));
    await user.click(screen.getByRole('button', { name: 'Guardar cambios' }));
    expect(await screen.findByText('El cargo no pertenece al área')).toBeInTheDocument();
  });

  it('avisa si la oferta a editar no existe', async () => {
    auth.api.mockRejectedValue(new ApiError(404, 'Oferta no encontrada'));
    renderEn('/ofertas/99/editar');
    expect(await screen.findByText('Oferta no encontrada')).toBeInTheDocument();
  });
});
