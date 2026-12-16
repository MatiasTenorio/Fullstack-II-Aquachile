import { fireEvent, render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import Tablero from './Tablero';
import { ApiError } from '../services/api';

const { auth } = vi.hoisted(() => ({ auth: { api: vi.fn(), usuarioActual: null } }));
vi.mock('../context/AuthContext', () => ({ useAuth: () => auth }));

const base = { cargo: 'Gruero', fechaSolicitud: '2026-12-01', responsableNombre: 'Evaluador Uno', responsableId: 7, plazo: '2026-12-11' };
const solicitudes = [
  { ...base, id: 1, candidatoNombre: 'Ana Pérez', estado: 'PENDIENTE', atrasada: true },
  { ...base, id: 2, candidatoNombre: 'Luis Soto', estado: 'EN_PROCESO', informeDisponible: true, entrevistaInicio: '2026-12-20T13:00:00Z' },
  { ...base, id: 3, candidatoNombre: 'Marta Díaz', estado: 'EN_PROCESO', informeDisponible: false },
  { ...base, id: 4, candidatoNombre: 'Pía Rojas', estado: 'EN_PAUSA', responsableNombre: 'Evaluador Dos', responsableId: 8 },
  { ...base, id: 5, candidatoNombre: 'Tomás Vera', estado: 'CANCELADO' },
];

const renderPagina = () => render(<MemoryRouter><Tablero /></MemoryRouter>);
const columna = (nombre) => screen.getByRole('region', { name: new RegExp(`^${nombre}:`) });
const tarjeta = (nombre) => screen.getByText(nombre).closest('article');

describe('Tablero', () => {
  beforeEach(() => {
    auth.api.mockReset();
    auth.usuarioActual = { rol: 'PROFESIONAL_EVALUADOR' };
    auth.api.mockImplementation(async (ruta, opciones) => (opciones?.method ? {} : solicitudes));
  });

  it('ordena las solicitudes en columnas y marca atrasos e informes', async () => {
    renderPagina();
    expect(await within(await screen.findByRole('region', { name: /^Pendiente:/ })).findByText('Ana Pérez')).toBeInTheDocument();
    expect(within(columna('En proceso')).getByText('Luis Soto')).toBeInTheDocument();
    expect(within(tarjeta('Ana Pérez')).getByText(/Atrasada/)).toBeInTheDocument();
    expect(within(tarjeta('Luis Soto')).getByText('Informe listo')).toBeInTheDocument();
    expect(screen.queryByText('Tomás Vera')).not.toBeInTheDocument();
    fireEvent.click(screen.getByLabelText('Mostrar canceladas'));
    expect(within(columna('Cancelada')).getByText('Tomás Vera')).toBeInTheDocument();
  });

  it('explica qué falta cuando el cambio requiere otro paso', async () => {
    const user = userEvent.setup();
    renderPagina();
    await screen.findByText('Ana Pérez');
    await user.selectOptions(screen.getByLabelText('Mover la solicitud de Ana Pérez'), 'EN_PROCESO');
    expect(screen.getByText(/al agendar la entrevista/)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Agendar entrevista' })).toHaveAttribute('href', '/solicitudes/1');
    await user.selectOptions(screen.getByLabelText('Mover la solicitud de Marta Díaz'), 'FINALIZADO');
    expect(screen.getByText(/primero sube el informe/)).toBeInTheDocument();
    await user.selectOptions(screen.getByLabelText('Mover la solicitud de Ana Pérez'), 'FINALIZADO');
    expect(screen.getByText('Ese cambio de estado no está permitido.')).toBeInTheDocument();
  });

  it('pausa con motivo y finaliza con resultado general', async () => {
    const user = userEvent.setup();
    renderPagina();
    await screen.findByText('Ana Pérez');
    await user.selectOptions(screen.getByLabelText('Mover la solicitud de Ana Pérez'), 'EN_PAUSA');
    await user.click(screen.getByRole('button', { name: 'Confirmar' }));
    expect(screen.getByText('Indica el motivo de la pausa')).toBeInTheDocument();
    await user.type(screen.getByLabelText('Motivo de la pausa'), 'Viaje del candidato');
    await user.click(screen.getByRole('button', { name: 'Confirmar' }));
    expect(auth.api).toHaveBeenCalledWith('/solicitudes/1/estado', expect.objectContaining({
      body: JSON.stringify({ estado: 'EN_PAUSA', motivo: 'Viaje del candidato' }),
    }));
    expect(await screen.findByText('Solicitud de Ana Pérez actualizada.')).toBeInTheDocument();

    await user.selectOptions(screen.getByLabelText('Mover la solicitud de Luis Soto'), 'FINALIZADO');
    await user.click(screen.getByRole('button', { name: 'Confirmar' }));
    expect(screen.getByText('Elige el resultado general de la evaluación')).toBeInTheDocument();
    await user.selectOptions(screen.getByLabelText('Resultado general'), 'RECOMENDABLE');
    await user.click(screen.getByRole('button', { name: 'Confirmar' }));
    expect(auth.api).toHaveBeenCalledWith('/solicitudes/2/estado', expect.objectContaining({
      body: JSON.stringify({ estado: 'FINALIZADO', resultado: 'RECOMENDABLE' }),
    }));
  });

  it('reanuda arrastrando y muestra el error del servidor', async () => {
    auth.api.mockImplementation(async (ruta, opciones) => {
      if (opciones?.method) throw new ApiError(409, 'No se puede pasar de EN_PAUSA a PENDIENTE');
      return solicitudes;
    });
    renderPagina();
    await screen.findByText('Pía Rojas');
    const datos = { getData: () => '4', setData: vi.fn() };
    fireEvent.dragStart(tarjeta('Pía Rojas'), { dataTransfer: datos });
    fireEvent.dragOver(columna('Pendiente'), { dataTransfer: datos });
    fireEvent.drop(columna('Pendiente'), { dataTransfer: datos });
    expect(await screen.findByText('No se puede pasar de EN_PAUSA a PENDIENTE')).toBeInTheDocument();
    // Soltar en la misma columna no hace nada
    fireEvent.drop(columna('En pausa'), { dataTransfer: datos });
  });

  it('a la jefatura le permite filtrar por evaluador sin mover tarjetas', async () => {
    auth.usuarioActual = { rol: 'JEFATURA' };
    const user = userEvent.setup();
    renderPagina();
    await screen.findByText('Ana Pérez');
    expect(screen.getByText(/Vista de consulta/)).toBeInTheDocument();
    expect(screen.queryByLabelText(/Mover la solicitud/)).not.toBeInTheDocument();
    await user.selectOptions(screen.getByLabelText('Evaluador'), '8');
    expect(screen.queryByText('Ana Pérez')).not.toBeInTheDocument();
    expect(screen.getByText('Pía Rojas')).toBeInTheDocument();
    await user.type(screen.getByLabelText('Buscar'), 'zzz');
    expect(screen.queryByText('Pía Rojas')).not.toBeInTheDocument();
  });

  it('avisa si no se puede cargar', async () => {
    auth.api.mockImplementation(async () => { throw new ApiError(500, 'Servidor no disponible'); });
    renderPagina();
    expect(await screen.findByText('Servidor no disponible')).toBeInTheDocument();
  });
});
