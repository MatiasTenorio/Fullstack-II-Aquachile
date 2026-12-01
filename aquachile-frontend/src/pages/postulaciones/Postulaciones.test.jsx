import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import Postulaciones from './Postulaciones';
import DetallePostulacion from './DetallePostulacion';
import { ApiError } from '../../services/api';

const { auth } = vi.hoisted(() => ({ auth: { api: vi.fn(), descargar: vi.fn() } }));
vi.mock('../../context/AuthContext', () => ({ useAuth: () => auth }));
vi.mock('../../components/CvPreview', () => ({ default: ({ nombreArchivo }) => <div>Vista previa de {nombreArchivo}</div> }));

const resumen = [
  { id: 7, candidatoNombre: 'Camila Rojas', candidatoCorreo: 'camila@correo.test', ofertaCargo: 'Operador Sala Control', estado: 'RECIBIDA', creadaEn: '2026-11-30T12:00:00Z' },
];
const detalle = {
  id: 7, estado: 'RECIBIDA', creadaEn: '2026-11-30T12:00:00Z', cvNombreArchivo: 'cv.pdf', solicitudId: null, solicitudEstado: null,
  motivoDescarte: null, postulacionesDelCandidato: 2,
  candidato: { id: 4, nombre: 'Camila Rojas', correo: 'camila@correo.test', telefono: '+56 9 1234 5678' },
  oferta: { id: 1, cargo: 'Operador Sala Control', familiaCargo: 'Operaciones', ubicacion: 'Puerto Montt', modalidad: 'PRESENCIAL', sueldoMin: 950000, sueldoMax: 1150000 },
};

function renderEn(ruta) {
  return render(
    <MemoryRouter initialEntries={[ruta]}>
      <Routes>
        <Route path="/postulaciones" element={<Postulaciones />} />
        <Route path="/postulaciones/:id" element={<DetallePostulacion />} />
        <Route path="/solicitudes/:id" element={<p>Solicitud abierta</p>} />
      </Routes>
    </MemoryRouter>
  );
}

describe('Postulaciones', () => {
  beforeEach(() => {
    auth.api.mockReset();
    auth.descargar.mockReset();
    global.URL.createObjectURL = vi.fn(() => 'blob:cv');
    global.URL.revokeObjectURL = vi.fn();
    auth.descargar.mockResolvedValue({ blob: new Blob(['%PDF']), nombre: 'cv.pdf' });
    auth.api.mockImplementation(async (ruta, opciones) => {
      if (ruta === '/ofertas') return [{ id: 1, cargo: 'Operador Sala Control', ubicacion: 'Puerto Montt' }];
      if (ruta === '/usuarios/evaluadores') return [{ id: 5, nombre: 'Pedro Evaluador' }];
      if (ruta === '/postulaciones/7/solicitud') return { id: 30 };
      if (ruta === '/postulaciones/7/descarte') return { ...detalle, estado: 'DESCARTADA', motivoDescarte: JSON.parse(opciones.body).motivo };
      if (ruta === '/postulaciones/7/reapertura') return detalle;
      if (ruta === '/postulaciones/7') return detalle;
      return resumen;
    });
  });

  it('lista las postulaciones y aplica el filtro de oferta que viene en la URL', async () => {
    renderEn('/postulaciones?oferta=1');
    expect(await screen.findByText('Camila Rojas')).toBeInTheDocument();
    expect(auth.api).toHaveBeenCalledWith('/postulaciones?ofertaId=1');
    expect(screen.getByText('Recibida', { selector: 'span' })).toBeInTheDocument();
  });

  it('filtra por estado y por texto', async () => {
    const user = userEvent.setup();
    renderEn('/postulaciones');
    await screen.findByText('Camila Rojas');
    await user.selectOptions(screen.getByLabelText('Filtrar por estado'), 'DESCARTADA');
    expect(auth.api).toHaveBeenLastCalledWith('/postulaciones?estado=DESCARTADA');
    auth.api.mockResolvedValue([]);
    await user.type(screen.getByLabelText('Buscar postulaciones'), 'zz');
    expect(await screen.findByText('No hay postulaciones con esos criterios.')).toBeInTheDocument();
  });

  it('abre el detalle al hacer clic en una fila', async () => {
    const user = userEvent.setup();
    renderEn('/postulaciones');
    await user.click(await screen.findByText('Camila Rojas'));
    expect(await screen.findByText('Postulación #7')).toBeInTheDocument();
  });

  it('avisa si no se pueden cargar las postulaciones', async () => {
    auth.api.mockRejectedValue(new ApiError(500, 'Error del servidor'));
    renderEn('/postulaciones');
    expect(await screen.findByText('Error del servidor')).toBeInTheDocument();
  });

  it('muestra el detalle con los datos y el CV', async () => {
    renderEn('/postulaciones/7');
    expect(await screen.findByText('Postulación #7')).toBeInTheDocument();
    expect(screen.getByText(/camila@correo.test/)).toBeInTheDocument();
    expect(screen.getByText(/Oferta: Operador Sala Control/)).toBeInTheDocument();
    expect(screen.getByText('2')).toBeInTheDocument(); // postulaciones del candidato
    expect(await screen.findByText('Vista previa de cv.pdf')).toBeInTheDocument();
    expect(auth.descargar).toHaveBeenCalledWith('/postulaciones/7/cv');
  });

  it('crea la solicitud con el evaluador elegido y la abre', async () => {
    const user = userEvent.setup();
    renderEn('/postulaciones/7');
    await screen.findByText('Postulación #7');
    const boton = screen.getByRole('button', { name: 'Crear solicitud' });
    expect(boton).toBeDisabled();
    await user.selectOptions(await screen.findByLabelText('Evaluador responsable'), '5');
    await user.click(boton);
    expect(auth.api).toHaveBeenCalledWith('/postulaciones/7/solicitud', expect.objectContaining({ body: JSON.stringify({ responsableId: 5 }) }));
    expect(await screen.findByText('Solicitud abierta')).toBeInTheDocument();
  });

  it('descarta con motivo y luego reabre', async () => {
    const user = userEvent.setup();
    renderEn('/postulaciones/7');
    await screen.findByText('Postulación #7');
    await user.click(screen.getByRole('button', { name: 'Descartar' }));
    await user.type(screen.getByRole('textbox'), 'No cumple requisitos');
    await user.click(screen.getByRole('button', { name: 'Descartar postulación' }));
    expect(await screen.findByText('Motivo: No cumple requisitos')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Reabrir' }));
    expect(await screen.findByText('Postulación reabierta.')).toBeInTheDocument();
  });

  it('muestra la solicitud vinculada y el error de una acción', async () => {
    const user = userEvent.setup();
    auth.api.mockImplementation(async (ruta) => {
      if (ruta === '/postulaciones/7') return { ...detalle, estado: 'DESCARTADA' , solicitudId: 30, solicitudEstado: 'PENDIENTE' };
      if (ruta === '/postulaciones/7/reapertura') throw new ApiError(409, 'Solo se reabren postulaciones descartadas');
      return [];
    });
    renderEn('/postulaciones/7');
    expect(await screen.findByRole('link', { name: 'Ver solicitud' })).toHaveAttribute('href', '/solicitudes/30');
    await user.click(screen.getByRole('button', { name: 'Reabrir' }));
    expect(await screen.findByText('Solo se reabren postulaciones descartadas')).toBeInTheDocument();
  });

  it('avisa si la postulación o su CV no se pueden cargar', async () => {
    auth.descargar.mockRejectedValue(new ApiError(404, 'CV no encontrado'));
    renderEn('/postulaciones/7');
    expect(await screen.findByText('CV no encontrado')).toBeInTheDocument();
    auth.api.mockRejectedValue(new ApiError(404, 'Postulación no encontrada'));
    renderEn('/postulaciones/8');
    expect(await screen.findByText('Postulación no encontrada')).toBeInTheDocument();
  });
});
