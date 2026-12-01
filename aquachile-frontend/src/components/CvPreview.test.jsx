import { render, screen, waitFor } from '@testing-library/react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import CvPreview from './CvPreview';

const { docx, cuadros } = vi.hoisted(() => ({
  docx: { renderAsync: vi.fn() },
  cuadros: { adaptarCuadrosDeTexto: vi.fn() },
}));
vi.mock('docx-preview', () => docx);
vi.mock('../utils/docxCuadrosTexto', () => cuadros);

describe('CvPreview', () => {
  beforeEach(() => {
    global.fetch = vi.fn(async () => ({ blob: async () => new Blob(['docx']) }));
    global.ResizeObserver = class { observe() {} disconnect() {} };
    docx.renderAsync.mockReset();
    cuadros.adaptarCuadrosDeTexto.mockReset();
    cuadros.adaptarCuadrosDeTexto.mockImplementation(async (blob) => ({ blob, adaptado: false }));
  });

  it('muestra un PDF con el visor del navegador', () => {
    render(<CvPreview url="blob:cv" nombreArchivo="CV.PDF" />);
    expect(screen.getByTitle('Previsualización del CV')).toHaveAttribute('src', 'blob:cv');
  });

  it('avisa que no puede mostrar otros formatos', () => {
    render(<CvPreview url="blob:cv" nombreArchivo="cv.doc" />);
    expect(screen.getByText(/No se puede previsualizar este formato \(doc\)/)).toBeInTheDocument();
    render(<CvPreview url="blob:cv" />);
    expect(screen.getByText(/\(desconocido\)/)).toBeInTheDocument();
  });

  it('dibuja un DOCX con docx-preview y lo ajusta al ancho', async () => {
    docx.renderAsync.mockImplementation(async (_blob, contenedor) => {
      const hoja = document.createElement('div');
      hoja.className = 'docx-wrapper';
      Object.defineProperty(hoja, 'scrollWidth', { value: 800 });
      Object.defineProperty(hoja, 'scrollHeight', { value: 1000 });
      contenedor.appendChild(hoja);
    });
    const { container } = render(<CvPreview url="blob:docx" nombreArchivo="cv.docx" />);
    await waitFor(() => expect(docx.renderAsync).toHaveBeenCalled());
    await waitFor(() => expect(container.querySelector('.cv-docx-marco').style.width).not.toBe(''));
    expect(fetch).toHaveBeenCalledWith('blob:docx');
  });

  it('avisa cuando el CV usaba cuadros de texto', async () => {
    cuadros.adaptarCuadrosDeTexto.mockImplementation(async (blob) => ({ blob, adaptado: true }));
    docx.renderAsync.mockResolvedValue();
    render(<CvPreview url="blob:docx" nombreArchivo="cv.docx" />);
    expect(await screen.findByText(/Vista adaptada/)).toBeInTheDocument();
  });

  it('muestra un error si no puede dibujar el documento', async () => {
    docx.renderAsync.mockRejectedValue(new Error('archivo dañado'));
    render(<CvPreview url="blob:docx" nombreArchivo="cv.docx" />);
    expect(await screen.findByText('No se pudo mostrar el CV. Usa el botón Descargar CV.')).toBeInTheDocument();
  });

  it('no actualiza nada si se cierra antes de terminar', async () => {
    let terminar;
    global.fetch = vi.fn(() => new Promise((resolver) => { terminar = resolver; }));
    const { unmount } = render(<CvPreview url="blob:docx" nombreArchivo="cv.docx" />);
    unmount();
    terminar({ blob: async () => new Blob(['x']) });
    await new Promise((r) => setTimeout(r, 0));
    expect(docx.renderAsync).not.toHaveBeenCalled();
  });
});
