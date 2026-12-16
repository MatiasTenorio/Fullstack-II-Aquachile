import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import CorreosEnviados from './CorreosEnviados';
import { ApiError } from '../services/api';

const { auth } = vi.hoisted(() => ({ auth: { api: vi.fn() } }));

// Promesa rechazada ya marcada como manejada (Vitest avisa si un rechazo queda pendiente en el espía)
const rechazo = (error) => {
  const promesa = Promise.reject(error);
  promesa.catch(() => {});
  return promesa;
};
vi.mock('../context/AuthContext', () => ({ useAuth: () => auth }));

const correos = [
  { id: 2, tipoEtiqueta: 'Confirmación de postulación', destinatario: 'felipe@gmail.com', entregadoA: 'demo@duocuc.cl',
    asunto: 'Recibimos tu postulación', estado: 'ENVIADO', detalle: null, enviadoEn: '2026-12-15T20:00:00Z' },
  { id: 1, tipoEtiqueta: 'Aviso de nueva postulación', destinatario: 'analista@aquachile.cl', entregadoA: null,
    asunto: 'Nueva postulación', estado: 'ERROR', detalle: 'API key is invalid', enviadoEn: '2026-12-15T19:00:00Z' },
];

describe('CorreosEnviados', () => {
  beforeEach(() => {
    auth.api.mockReset();
  });

  it('lista los correos con su resultado y filtra por estado', async () => {
    auth.api.mockResolvedValue(correos);
    const user = userEvent.setup();
    render(<CorreosEnviados />);
    expect(await screen.findByText('felipe@gmail.com')).toBeInTheDocument();
    expect(screen.getByText('entregado a demo@duocuc.cl')).toBeInTheDocument();
    expect(screen.getByText(/Modo demostración activo/)).toBeInTheDocument();
    expect(screen.getByText('API key is invalid')).toBeInTheDocument();
    await user.selectOptions(screen.getByLabelText('Resultado'), 'ERROR');
    expect(screen.queryByText('felipe@gmail.com')).not.toBeInTheDocument();
    await user.selectOptions(screen.getByLabelText('Resultado'), 'OMITIDO');
    expect(screen.getByText('No hay correos registrados.')).toBeInTheDocument();
  });

  it('muestra el error si no carga', async () => {
    auth.api.mockImplementation(() => rechazo(new ApiError(403, 'Acceso denegado')));
    render(<CorreosEnviados />);
    expect(await screen.findByText('Acceso denegado')).toBeInTheDocument();
  });

  it('usa un mensaje genérico ante un error desconocido', async () => {
    auth.api.mockImplementation(() => rechazo(new Error('x')));
    render(<CorreosEnviados />);
    expect(await screen.findByText('No se pudo cargar el registro de correos.')).toBeInTheDocument();
  });
});
