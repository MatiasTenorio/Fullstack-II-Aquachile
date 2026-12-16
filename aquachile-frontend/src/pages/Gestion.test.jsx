import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import Gestion from './Gestion';
import { ApiError } from '../services/api';

const { auth } = vi.hoisted(() => ({ auth: { api: vi.fn() } }));
vi.mock('../context/AuthContext', () => ({ useAuth: () => auth }));

const datos = {
  totales: { postulaciones: 12, solicitudes: 9, pendientes: 3, enProceso: 2, enPausa: 1, finalizadas: 3, canceladas: 0,
    entrevistasAgendadas: 2, atrasadas: 1, promedioDiasCierre: 6.5 },
  solicitudesPorEstado: { PENDIENTE: 3, EN_PROCESO: 2, EN_PAUSA: 1, CANCELADO: 0, FINALIZADO: 3 },
  postulacionesPorEstado: { RECIBIDA: 5, EN_EVALUACION: 4, DESCARTADA: 3 },
  resultados: { Recomendable: 2, 'Recomendable con observaciones': 1, 'No recomendable': 0 },
  porEvaluador: [
    { evaluadorId: 7, nombre: 'Evaluador Uno', pendientes: 2, enProceso: 1, enPausa: 1, finalizadas: 2, atrasadas: 1, entrevistasAgendadas: 1, abiertas: 4 },
    { evaluadorId: 8, nombre: 'Evaluador Dos', pendientes: 1, enProceso: 1, enPausa: 0, finalizadas: 1, atrasadas: 0, entrevistasAgendadas: 1, abiertas: 2 },
  ],
  atrasadas: [{ solicitudId: 4, candidato: 'Ana Pérez', cargo: 'Gruero', evaluador: 'Evaluador Uno', estado: 'PENDIENTE',
    fechaSolicitud: '2026-11-20', plazo: '2026-11-30', diasAtraso: 15 }],
  porMes: [{ mes: '2026-07', creadas: 0, finalizadas: 0 }, { mes: '2026-12', creadas: 5, finalizadas: 2 }],
  plazoDias: 10,
};

describe('Gestion', () => {
  beforeEach(() => {
    auth.api.mockReset();
    auth.api.mockResolvedValue(datos);
  });

  it('muestra indicadores, gráficos, carga por evaluador y atrasos', async () => {
    render(<MemoryRouter><Gestion /></MemoryRouter>);
    expect(await screen.findByText('Postulaciones')).toBeInTheDocument();
    expect(screen.getByText('6.5 d')).toBeInTheDocument();
    expect(screen.getByText('Atrasadas (más de 10 días)')).toBeInTheDocument();
    expect(screen.getByRole('region', { name: 'Solicitudes por estado' })).toBeInTheDocument();
    expect(screen.getByText('dic 26')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Ana Pérez' })).toHaveAttribute('href', '/solicitudes/4');
    expect(screen.getByText('15 días')).toBeInTheDocument();
    expect(screen.getAllByText('Evaluador Uno').length).toBeGreaterThan(0);
  });

  it('aplica y limpia los filtros', async () => {
    const user = userEvent.setup();
    render(<MemoryRouter><Gestion /></MemoryRouter>);
    await screen.findByText('Postulaciones');
    await user.selectOptions(screen.getByLabelText('Evaluador'), '8');
    expect(auth.api).toHaveBeenLastCalledWith('/gestion?evaluadorId=8');
    auth.api.mockResolvedValue({ ...datos, atrasadas: [], totales: { ...datos.totales, atrasadas: 0, promedioDiasCierre: null } });
    await user.type(screen.getByLabelText('Desde'), '2026-12-01');
    expect(auth.api).toHaveBeenLastCalledWith('/gestion?evaluadorId=8&desde=2026-12-01');
    expect(await screen.findByText(/No hay solicitudes atrasadas/)).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Limpiar' }));
    expect(auth.api).toHaveBeenLastCalledWith('/gestion');
  });

  it('muestra el error del servidor', async () => {
    auth.api.mockImplementation(async () => { throw new ApiError(400, 'La fecha final no puede ser anterior a la inicial'); });
    render(<MemoryRouter><Gestion /></MemoryRouter>);
    expect(await screen.findByText('La fecha final no puede ser anterior a la inicial')).toBeInTheDocument();
  });
});
