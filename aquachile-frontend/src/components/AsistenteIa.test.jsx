import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import AsistenteIa from './AsistenteIa';
import { ApiError } from '../services/api';

const { auth } = vi.hoisted(() => ({ auth: { api: vi.fn(), usuarioActual: { rol: 'PROFESIONAL_EVALUADOR' } } }));
vi.mock('../context/AuthContext', () => ({ useAuth: () => auth }));

function renderAsistente() {
  return render(<MemoryRouter><AsistenteIa /></MemoryRouter>);
}

describe('AsistenteIa', () => {
  beforeEach(() => {
    auth.api.mockReset();
    auth.api.mockImplementation(async (ruta, opciones) => {
      if (ruta === '/ia/estado') return { disponible: true };
      const { mensajes } = JSON.parse(opciones.body);
      return { respuesta: `Tienes ${mensajes.length} mensaje(s). Revisa /solicitudes/12 en el detalle.` };
    });
  });

  it('explica cómo activarlo si la IA no está configurada', async () => {
    const user = userEvent.setup();
    auth.api.mockResolvedValue({ disponible: false });
    renderAsistente();
    await user.click(await screen.findByRole('button', { name: /asistente/i }));
    expect(screen.getByText(/no está activado en este servidor/)).toBeInTheDocument();
    expect(screen.queryByLabelText('Pregunta para el asistente')).not.toBeInTheDocument();
  });

  it('también lo explica si no se puede consultar el estado', async () => {
    const user = userEvent.setup();
    auth.api.mockRejectedValue(new Error('red'));
    renderAsistente();
    await user.click(await screen.findByRole('button', { name: /asistente/i }));
    expect(screen.getByText(/no está activado en este servidor/)).toBeInTheDocument();
  });

  it('responde una sugerencia y convierte las rutas en enlaces', async () => {
    const user = userEvent.setup();
    renderAsistente();
    await user.click(await screen.findByRole('button', { name: /asistente/i }));
    await user.click(screen.getByRole('button', { name: '¿Qué tengo pendiente esta semana?' }));

    expect(auth.api).toHaveBeenCalledWith('/asistente/mensajes', expect.objectContaining({
      body: JSON.stringify({ mensajes: [{ rol: 'usuario', texto: '¿Qué tengo pendiente esta semana?' }] }),
    }));
    expect(await screen.findByRole('link', { name: '/solicitudes/12' })).toHaveAttribute('href', '/solicitudes/12');
    expect(screen.getByText(/Tienes 1 mensaje/)).toBeInTheDocument();
  });

  it('envía la conversación completa, permite reiniciarla y cerrar', async () => {
    const user = userEvent.setup();
    renderAsistente();
    await user.click(await screen.findByRole('button', { name: /asistente/i }));
    await user.type(screen.getByLabelText('Pregunta para el asistente'), 'Hola');
    await user.click(screen.getByRole('button', { name: 'Enviar pregunta' }));
    await screen.findByText(/Tienes 1 mensaje/);
    await user.type(screen.getByLabelText('Pregunta para el asistente'), '¿Y cómo agendo?{enter}');
    expect(await screen.findByText(/Tienes 3 mensaje/)).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Nueva conversación' }));
    expect(screen.queryByText(/Tienes 3 mensaje/)).not.toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Cerrar asistente' }));
    expect(screen.queryByLabelText('Asistente de IA')).not.toBeInTheDocument();
  });

  it('muestra el error del servidor y no envía preguntas vacías', async () => {
    const user = userEvent.setup();
    renderAsistente();
    await user.click(await screen.findByRole('button', { name: /asistente/i }));
    expect(screen.getByRole('button', { name: 'Enviar pregunta' })).toBeDisabled();
    auth.api.mockRejectedValueOnce(new ApiError(429, 'Se alcanzó el límite de uso gratuito de Groq.'));
    await user.type(screen.getByLabelText('Pregunta para el asistente'), 'Hola{enter}');
    expect(await screen.findByText('Se alcanzó el límite de uso gratuito de Groq.')).toBeInTheDocument();
  });

  it('muestra la negrita y quita las marcas de Markdown de la respuesta', async () => {
    const user = userEvent.setup();
    auth.api.mockImplementation(async (ruta) => (ruta === '/ia/estado'
      ? { disponible: true }
      : { respuesta: '## Resumen\nRevisa **Postulaciones** en la ruta `/postulaciones`.' }));
    renderAsistente();
    await user.click(await screen.findByRole('button', { name: /asistente/i }));
    await user.click(screen.getByRole('button', { name: '¿Cómo agendo una entrevista?' }));
    expect(await screen.findByText('Postulaciones', { selector: 'strong' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: '/postulaciones' })).toHaveAttribute('href', '/postulaciones');
    const mensaje = screen.getByText(/Revisa/).closest('.asistente-mensaje');
    expect(mensaje.textContent).not.toMatch(/[`*#]/);
  });

  it('actualiza el aviso de uso diario después de cada respuesta', async () => {
    const user = userEvent.setup();
    let consultas = 0;
    auth.api.mockImplementation(async (ruta) => {
      if (ruta !== '/ia/estado') return { respuesta: 'Listo.' };
      consultas += 1;
      return consultas === 1
        ? { disponible: true, uso: { nivel: 'NORMAL', porcentaje: 50 } }
        : { disponible: true, uso: { nivel: 'AGOTADO', porcentaje: 100, disponibleDesde: '2026-12-03T18:30:00Z' } };
    });
    renderAsistente();
    await user.click(await screen.findByRole('button', { name: /asistente/i }));
    expect(screen.queryByRole('status')).not.toBeInTheDocument();
    await user.type(screen.getByLabelText('Pregunta para el asistente'), 'Hola{enter}');
    expect(await screen.findByText(/Se agotó el uso gratuito de IA por hoy/)).toBeInTheDocument();
    await user.type(screen.getByLabelText('Pregunta para el asistente'), 'Otra');
    expect(screen.getByRole('button', { name: 'Enviar pregunta' })).toBeDisabled();
  });

  it('cierra el panel al seguir un enlace', async () => {
    const user = userEvent.setup();
    renderAsistente();
    await user.click(await screen.findByRole('button', { name: /asistente/i }));
    await user.click(screen.getByRole('button', { name: '¿Cómo agendo una entrevista?' }));
    await user.click(await screen.findByRole('link', { name: '/solicitudes/12' }));
    expect(screen.queryByLabelText('Asistente de IA')).not.toBeInTheDocument();
  });
});
