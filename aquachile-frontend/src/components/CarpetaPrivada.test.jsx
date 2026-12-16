import { fireEvent, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import CarpetaPrivada from './CarpetaPrivada';
import { ApiError } from '../services/api';

const { auth } = vi.hoisted(() => ({ auth: { api: vi.fn(), descargar: vi.fn() } }));
vi.mock('../context/AuthContext', () => ({ useAuth: () => auth }));
const { guardar } = vi.hoisted(() => ({ guardar: vi.fn() }));
vi.mock('../services/api', async (original) => ({ ...(await original()), guardarArchivo: guardar }));

const carpeta = {
  codigo: 'AQ-7K3M9Q', oferta: 'Operador Sala Control', creadaEn: '2026-12-15T20:00:00Z',
  archivos: [
    { tipo: 'CV', etiqueta: 'Currículum', nombre: 'CV - AQ-7K3M9Q.pdf', descarga: '/postulaciones/5/cv' },
    { tipo: 'INFORME', etiqueta: 'Informe psicolaboral', nombre: 'informe.pdf', descarga: '/solicitudes/12/informe' },
  ],
};

describe('CarpetaPrivada', () => {
  beforeEach(() => {
    auth.api.mockReset();
    auth.descargar.mockReset();
    guardar.mockReset();
  });

  it('muestra el código único, la oferta y los archivos, y los descarga', async () => {
    auth.api.mockResolvedValue(carpeta);
    auth.descargar.mockResolvedValue({ blob: new Blob(['x']), nombre: 'CV - AQ-7K3M9Q.pdf' });
    const user = userEvent.setup();
    render(<CarpetaPrivada ruta="/postulaciones/5" />);
    expect(await screen.findByText('AQ-7K3M9Q')).toBeInTheDocument();
    expect(screen.getByText(/Oferta: Operador Sala Control/)).toBeInTheDocument();
    expect(screen.getByText('informe.pdf')).toBeInTheDocument();
    expect(auth.api).toHaveBeenCalledWith('/postulaciones/5/carpeta');
    await user.click(screen.getByRole('button', { name: 'Descargar Currículum' }));
    expect(auth.descargar).toHaveBeenCalledWith('/postulaciones/5/cv');
    expect(guardar).toHaveBeenCalled();
  });

  it('avisa si no se puede descargar y si la carpeta no carga', async () => {
    auth.api.mockResolvedValueOnce({ codigo: null, archivos: [carpeta.archivos[0]] });
    auth.descargar.mockRejectedValue(new ApiError(403, 'Acceso denegado'));
    const user = userEvent.setup();
    const { unmount } = render(<CarpetaPrivada ruta="/solicitudes/12" />);
    expect(await screen.findByText(/anterior a las carpetas/)).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Descargar Currículum' }));
    expect(await screen.findByText('Acceso denegado')).toBeInTheDocument();
    unmount();

    auth.api.mockRejectedValueOnce(new Error('red'));
    render(<CarpetaPrivada ruta="/solicitudes/12" />);
    expect(await screen.findByText('No se pudo cargar la carpeta.')).toBeInTheDocument();
  });

  it('exige la autorización del candidato y valida el archivo antes de subir anotaciones', async () => {
    auth.api.mockImplementation(async (ruta, opciones) => (opciones?.method === 'POST' ? { id: 12 } : { ...carpeta, archivos: [] }));
    const onActualizada = vi.fn();
    const user = userEvent.setup();
    render(<CarpetaPrivada ruta="/solicitudes/12" solicitudId="12" puedeSubirAnotaciones onActualizada={onActualizada} />);
    expect(await screen.findByText('Todavía no hay archivos.')).toBeInTheDocument();
    const boton = screen.getByRole('button', { name: 'Subir anotaciones o transcripción' });
    expect(boton).toBeDisabled();
    await user.click(screen.getByLabelText(/El candidato autorizó/));
    expect(boton).toBeEnabled();

    const input = screen.getByTestId('input-anotaciones');
    fireEvent.change(input, { target: { files: [new File(['x'], 'audio.mp3')] } });
    expect(await screen.findByText(/PDF, DOC, DOCX o TXT/)).toBeInTheDocument();
    const grande = new File(['x'], 'notas.txt');
    Object.defineProperty(grande, 'size', { value: 6 * 1024 * 1024 });
    fireEvent.change(input, { target: { files: [grande] } });
    expect(await screen.findByText(/5 MB/)).toBeInTheDocument();

    fireEvent.change(input, { target: { files: [new File(['Notas de la entrevista'], 'notas.txt')] } });
    expect(await screen.findByText('Anotaciones guardadas en la carpeta privada.')).toBeInTheDocument();
    expect(auth.api).toHaveBeenCalledWith('/solicitudes/12/anotaciones?autorizado=true', expect.objectContaining({ method: 'POST' }));
    expect(onActualizada).toHaveBeenCalledWith({ id: 12 });
  });

  it('informa el error del backend al subir', async () => {
    auth.api.mockImplementation(async (ruta, opciones) => {
      if (opciones?.method === 'POST') throw new ApiError(409, 'Solo mientras la solicitud está en proceso');
      return { ...carpeta, archivos: [] };
    });
    const user = userEvent.setup();
    render(<CarpetaPrivada ruta="/solicitudes/12" solicitudId="12" puedeSubirAnotaciones />);
    await user.click(await screen.findByLabelText(/El candidato autorizó/));
    fireEvent.change(screen.getByTestId('input-anotaciones'), { target: { files: [new File(['x'], 'notas.pdf')] } });
    expect(await screen.findByText('Solo mientras la solicitud está en proceso')).toBeInTheDocument();
  });
});
