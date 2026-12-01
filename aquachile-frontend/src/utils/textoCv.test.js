import JSZip from 'jszip';
import { describe, it, expect, vi } from 'vitest';
import { ErrorTextoCv, extraerTextoCv, limpiarTexto, textoDeDocx } from './textoCv';

vi.mock('pdfjs-dist', () => ({
  GlobalWorkerOptions: {},
  getDocument: vi.fn(({ data }) => ({
    promise: data.length === 0
      ? Promise.reject(new Error('vacío'))
      : Promise.resolve({
        numPages: 2,
        getPage: async (n) => ({
          getTextContent: async () => ({
            items: [
              { str: `Página ${n}: Técnico en Acuicultura con experiencia`, hasEOL: true },
              { str: 'en sala de control de pisciculturas del sur de Chile.', hasEOL: false },
            ],
          }),
        }),
      }),
    destroy: async () => {},
  })),
}));
vi.mock('pdfjs-dist/build/pdf.worker.min.mjs?url', () => ({ default: '/pdf.worker.js' }));

const W = 'xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" xmlns:mc="http://schemas.openxmlformats.org/markup-compatibility/2006"';

async function docx(cuerpo) {
  const zip = new JSZip();
  zip.file('word/document.xml', `<?xml version="1.0"?><w:document ${W}><w:body>${cuerpo}</w:body></w:document>`);
  return zip.generateAsync({ type: 'arraybuffer' });
}

const p = (texto) => `<w:p><w:r><w:t>${texto}</w:t></w:r></w:p>`;

function archivo(contenido, nombre) {
  // jsdom no siempre trae Blob.arrayBuffer: se entrega un objeto con lo mínimo que se usa
  return { blob: { arrayBuffer: async () => contenido }, nombre };
}

describe('textoCv', () => {
  it('limpia espacios y líneas en blanco repetidas', () => {
    expect(limpiarTexto('  Hola   mundo \n\n\n\nChao\t\tamigo  ')).toBe('Hola mundo\n\nChao amigo');
  });

  it('lee los párrafos de un DOCX, con tabulaciones y saltos de línea', async () => {
    const contenido = await docx(`${p('Perfil')}<w:p><w:r><w:t>Uno</w:t><w:tab/><w:t>Dos</w:t><w:br/><w:t>Tres</w:t></w:r></w:p>`);
    expect(await textoDeDocx(contenido)).toBe('Perfil\nUno Dos\nTres');
  });

  it('incluye los cuadros de texto sin repetir su copia de respaldo', async () => {
    const cuadro = `<w:p><w:r><mc:AlternateContent><mc:Choice><w:txbxContent>${p('Dentro del cuadro')}</w:txbxContent></mc:Choice>`
      + `<mc:Fallback><w:txbxContent>${p('Dentro del cuadro')}</w:txbxContent></mc:Fallback></mc:AlternateContent></w:r></w:p>`;
    const texto = await textoDeDocx(await docx(`${p('Antes')}${cuadro}${p('Después')}`));
    expect(texto).toBe('Antes\nDentro del cuadro\nDespués');
  });

  it('avisa si el DOCX no se puede abrir o no tiene documento', async () => {
    await expect(textoDeDocx(new ArrayBuffer(4))).rejects.toThrow('No se pudo abrir el archivo DOCX.');
    const vacio = await new JSZip().file('otro.xml', '<a/>').generateAsync({ type: 'arraybuffer' });
    await expect(textoDeDocx(vacio)).rejects.toThrow('no tiene contenido legible');
  });

  it('extrae el texto de un CV en DOCX con suficiente contenido', async () => {
    const contenido = await docx(p('Técnico en Acuicultura con cuatro años de experiencia en sala de control y monitoreo SCADA.'));
    expect(await extraerTextoCv(archivo(contenido).blob, 'cv.DOCX')).toContain('Técnico en Acuicultura');
  });

  it('extrae el texto de todas las páginas de un PDF', async () => {
    const texto = await extraerTextoCv(archivo(new ArrayBuffer(8)).blob, 'cv.pdf');
    expect(texto).toContain('Página 1: Técnico en Acuicultura con experiencia\nen sala de control');
    expect(texto).toContain('Página 2:');
  });

  it('avisa si el PDF no se puede abrir', async () => {
    await expect(extraerTextoCv(archivo(new ArrayBuffer(0)).blob, 'cv.pdf')).rejects.toThrow('No se pudo abrir el archivo PDF.');
  });

  it('rechaza formatos que no puede leer y CV sin texto', async () => {
    await expect(extraerTextoCv(archivo(new ArrayBuffer(8)).blob, 'cv.doc')).rejects.toBeInstanceOf(ErrorTextoCv);
    await expect(extraerTextoCv(archivo(await docx(p('Corto'))).blob, 'cv.docx')).rejects.toThrow('imagen escaneada');
  });
});
