import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import AnalisisIa from './AnalisisIa';
import { ApiError } from '../services/api';
import { ErrorTextoCv } from '../utils/textoCv';

const { auth, lector } = vi.hoisted(() => ({ auth: { api: vi.fn() }, lector: { extraerTextoCv: vi.fn() } }));
vi.mock('../context/AuthContext', () => ({ useAuth: () => auth }));
vi.mock('../utils/textoCv', async (original) => ({ ...(await original()), extraerTextoCv: lector.extraerTextoCv }));

const cv = { blob: new Blob(['x']), nombre: 'cv.pdf' };
const analisis = {
  id: 9, modelo: 'llama-3.3-70b-versatile', caracteresEnviados: 1500, datosOcultados: 7,
  generadoPor: 'Analista Prueba', generadoEn: '2026-11-30T20:00:00Z', revisado: false,
  revisadoPor: null, revisadoEn: null, conclusion: null, comentario: null,
  resultado: {
    resumen: 'Operadora con 4 años en sala de control.', puntaje: 68, nivel: 'MEDIA',
    fortalezas: ['Manejo de SCADA'], brechas: ['No menciona primeros auxilios'],
    criterios: [
      { id: 'requisitos', nombre: 'Requisitos del cargo', descripcion: 'Cumple requisitos', peso: 40, puntaje: 80, evidencia: 'Técnico en acuicultura' },
      { id: 'experiencia', nombre: 'Experiencia en funciones similares', descripcion: 'Funciones', peso: 30, puntaje: 70, evidencia: '4 años' },
    ],
    preguntas: [{ pregunta: '¿Cómo actúas ante una alarma?', objetivo: 'Emergencias' }, { pregunta: '¿Qué SCADA usaste?', objetivo: '' }],
  },
};
const vista = { textoEnviado: '[CANDIDATO]\nTécnico en Acuicultura', datosOcultados: 5, recortado: true, proveedor: 'Groq', modelo: 'llama-3.3-70b-versatile' };

function configurar({ disponible = true, ultimo = null } = {}) {
  auth.api.mockImplementation(async (ruta, opciones) => {
    if (ruta === '/ia/estado') return { disponible, proveedor: 'Groq', modelo: 'llama-3.3-70b-versatile' };
    if (ruta.endsWith('/vista-previa')) return vista;
    if (ruta === '/postulaciones/4/analisis-ia' && opciones?.method === 'POST') return analisis;
    if (ruta === '/postulaciones/4/analisis-ia') return ultimo;
    if (ruta === '/analisis-ia/9/revision') {
      const { conclusion, comentario } = JSON.parse(opciones.body);
      return { ...analisis, revisado: true, revisadoPor: 'Analista Prueba', revisadoEn: '2026-11-30T21:00:00Z', conclusion, comentario };
    }
    throw new Error(`ruta inesperada ${ruta}`);
  });
}

describe('AnalisisIa', () => {
  beforeEach(() => {
    auth.api.mockReset();
    lector.extraerTextoCv.mockReset();
    lector.extraerTextoCv.mockResolvedValue('Valentina Soto, Técnico en Acuicultura...');
  });

  it('avisa si la IA no está activada', async () => {
    configurar({ disponible: false });
    render(<AnalisisIa rutaBase="/postulaciones/4" cv={cv} />);
    expect(await screen.findByText('El análisis con IA no está activado en este servidor.')).toBeInTheDocument();
  });

  it('tampoco se muestra si no se puede consultar el estado', async () => {
    auth.api.mockRejectedValue(new Error('red'));
    render(<AnalisisIa rutaBase="/postulaciones/4" cv={cv} />);
    expect(await screen.findByText('El análisis con IA no está activado en este servidor.')).toBeInTheDocument();
  });

  it('muestra el texto que se enviará antes de analizar y luego el resultado', async () => {
    const user = userEvent.setup();
    configurar();
    render(<AnalisisIa rutaBase="/postulaciones/4" cv={cv} />);

    await user.click(await screen.findByRole('button', { name: /analizar cv con ia/i }));
    expect(lector.extraerTextoCv).toHaveBeenCalledWith(cv.blob, 'cv.pdf');
    expect(await screen.findByLabelText('Texto que se enviará a la IA')).toHaveTextContent('[CANDIDATO]');
    expect(screen.getByText(/se enviará solo el comienzo/)).toBeInTheDocument();
    expect(auth.api).not.toHaveBeenCalledWith('/postulaciones/4/analisis-ia', expect.objectContaining({ method: 'POST' }));

    await user.click(screen.getByRole('button', { name: 'Enviar a la IA' }));
    expect(auth.api).toHaveBeenCalledWith('/postulaciones/4/analisis-ia', expect.objectContaining({
      method: 'POST', body: JSON.stringify({ textoCv: 'Valentina Soto, Técnico en Acuicultura...' }),
    }));
    expect(await screen.findByText('68')).toBeInTheDocument();
    expect(screen.getByText('Coincidencia media')).toBeInTheDocument();
    expect(screen.getByText('Requisitos del cargo')).toBeInTheDocument();
    expect(screen.getByText('40%')).toBeInTheDocument();
    expect(screen.getByText('Técnico en acuicultura')).toBeInTheDocument();
    expect(screen.getByText('¿Cómo actúas ante una alarma?')).toBeInTheDocument();
    expect(screen.getByText('Busca confirmar: Emergencias')).toBeInTheDocument();
    expect(screen.getByText(/Pendiente de revisión humana/)).toBeInTheDocument();
    expect(screen.getByText(/se ocultaron 7 datos personales/)).toBeInTheDocument();
  });

  it('permite cancelar antes de enviar', async () => {
    const user = userEvent.setup();
    configurar();
    render(<AnalisisIa rutaBase="/postulaciones/4" cv={cv} />);
    await user.click(await screen.findByRole('button', { name: /analizar cv con ia/i }));
    await user.click(await screen.findByRole('button', { name: 'Cancelar' }));
    expect(screen.queryByLabelText('Texto que se enviará a la IA')).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: /analizar cv con ia/i })).toBeEnabled();
  });

  it('muestra los errores al leer el CV y al analizar', async () => {
    const user = userEvent.setup();
    configurar();
    lector.extraerTextoCv.mockRejectedValueOnce(new ErrorTextoCv('El análisis con IA solo lee CV en PDF o DOCX.'));
    render(<AnalisisIa rutaBase="/postulaciones/4" cv={cv} />);
    await user.click(await screen.findByRole('button', { name: /analizar cv con ia/i }));
    expect(await screen.findByText('El análisis con IA solo lee CV en PDF o DOCX.')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /analizar cv con ia/i }));
    await screen.findByLabelText('Texto que se enviará a la IA');
    auth.api.mockRejectedValueOnce(new ApiError(429, 'Se alcanzó el límite de uso gratuito de Groq.'));
    await user.click(screen.getByRole('button', { name: 'Enviar a la IA' }));
    expect(await screen.findByText('Se alcanzó el límite de uso gratuito de Groq.')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Enviar a la IA' })).toBeEnabled();
  });

  it('exige comentario cuando hay diferencias y registra la revisión', async () => {
    const user = userEvent.setup();
    configurar({ ultimo: analisis });
    render(<AnalisisIa rutaBase="/postulaciones/4" cv={cv} />);
    expect(await screen.findByRole('button', { name: /generar un análisis nuevo/i })).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Registrar revisión' }));
    expect(screen.getByText('Indica si estás de acuerdo con el análisis')).toBeInTheDocument();
    await user.click(screen.getByLabelText('Tengo diferencias'));
    await user.click(screen.getByRole('button', { name: 'Registrar revisión' }));
    expect(screen.getByText('Explica en qué no estás de acuerdo')).toBeInTheDocument();

    await user.type(screen.getByLabelText(/comentario/i), 'Tiene más experiencia en SCADA');
    await user.click(screen.getByRole('button', { name: 'Registrar revisión' }));
    expect(await screen.findByText(/Revisado por Analista Prueba/)).toBeInTheDocument();
    expect(screen.getByText('Comentario: Tiene más experiencia en SCADA')).toBeInTheDocument();
  });

  it('registra el acuerdo y muestra el error si falla', async () => {
    const user = userEvent.setup();
    configurar({ ultimo: analisis });
    render(<AnalisisIa rutaBase="/postulaciones/4" cv={cv} />);
    await user.click(await screen.findByLabelText('Estoy de acuerdo'));
    auth.api.mockRejectedValueOnce(new ApiError(403, 'Solo el analista revisa los análisis de postulaciones'));
    await user.click(screen.getByRole('button', { name: 'Registrar revisión' }));
    expect(await screen.findByText('Solo el analista revisa los análisis de postulaciones')).toBeInTheDocument();
    configurar({ ultimo: analisis });
    await user.click(screen.getByRole('button', { name: 'Registrar revisión' }));
    expect(await screen.findByText(/de acuerdo con la orientación/)).toBeInTheDocument();
  });

  it('no permite analizar mientras el CV no está cargado', async () => {
    configurar();
    render(<AnalisisIa rutaBase="/postulaciones/4" cv={null} />);
    expect(await screen.findByRole('button', { name: /analizar cv con ia/i })).toBeDisabled();
  });
});
