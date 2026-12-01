import JSZip from 'jszip';

// Saca el texto de un CV (PDF o DOCX) en el navegador, para enviarlo al análisis con IA.
// El archivo no sale del sistema: solo su texto, y el backend le quita los datos personales.

const W = 'http://schemas.openxmlformats.org/wordprocessingml/2006/main';
const MC = 'http://schemas.openxmlformats.org/markup-compatibility/2006';

export class ErrorTextoCv extends Error {}

function extension(nombre) {
  return (nombre ?? '').split('.').pop().toLowerCase();
}

// Ordena el texto en líneas limpias, sin espacios repetidos ni líneas en blanco de más.
export function limpiarTexto(texto) {
  return texto
    .split('\n')
    .map((linea) => linea.replace(/[ \t ]+/g, ' ').trim())
    .join('\n')
    .replace(/\n{3,}/g, '\n\n')
    .trim();
}

function dentroDeFallback(nodo) {
  for (let actual = nodo.parentNode; actual; actual = actual.parentNode) {
    if (actual.nodeType === 1 && actual.namespaceURI === MC && actual.localName === 'Fallback') return true;
  }
  return false;
}

function parrafoDe(nodo) {
  for (let actual = nodo.parentNode; actual; actual = actual.parentNode) {
    if (actual.nodeType === 1 && actual.namespaceURI === W && actual.localName === 'p') return actual;
  }
  return null;
}

// DOCX: recorre el documento en orden y arma una línea por párrafo. Incluye el texto de los cuadros
// de texto, pero no su copia de respaldo (mc:Fallback), que repetiría todo.
export async function textoDeDocx(contenido) {
  let zip;
  try {
    zip = await JSZip.loadAsync(contenido);
  } catch {
    throw new ErrorTextoCv('No se pudo abrir el archivo DOCX.');
  }
  const archivo = zip.file('word/document.xml');
  if (!archivo) throw new ErrorTextoCv('El archivo DOCX no tiene contenido legible.');
  const xml = new DOMParser().parseFromString(await archivo.async('string'), 'application/xml');
  const partes = [];
  let parrafoActual = null;
  const nodos = xml.getElementsByTagNameNS(W, '*');
  for (const nodo of nodos) {
    if (!['t', 'tab', 'br'].includes(nodo.localName) || dentroDeFallback(nodo)) continue;
    const parrafo = parrafoDe(nodo);
    if (parrafo !== parrafoActual) {
      if (parrafoActual) partes.push('\n');
      parrafoActual = parrafo;
    }
    if (nodo.localName === 't') partes.push(nodo.textContent);
    else if (nodo.localName === 'tab') partes.push(' ');
    else partes.push('\n');
  }
  return limpiarTexto(partes.join(''));
}

// PDF: usa pdf.js (se carga solo cuando hace falta, para no hacer más pesada la aplicación).
export async function textoDePdf(contenido) {
  const pdfjs = await import('pdfjs-dist');
  const { default: urlTrabajador } = await import('pdfjs-dist/build/pdf.worker.min.mjs?url');
  pdfjs.GlobalWorkerOptions.workerSrc = urlTrabajador;
  const carga = pdfjs.getDocument({ data: new Uint8Array(contenido) });
  let documento;
  try {
    documento = await carga.promise;
  } catch {
    throw new ErrorTextoCv('No se pudo abrir el archivo PDF.');
  }
  const paginas = [];
  for (let numero = 1; numero <= documento.numPages; numero += 1) {
    const pagina = await documento.getPage(numero);
    const { items } = await pagina.getTextContent();
    paginas.push(items.map((item) => item.str + (item.hasEOL ? '\n' : '')).join(''));
  }
  await carga.destroy();
  return limpiarTexto(paginas.join('\n\n'));
}

export async function extraerTextoCv(blob, nombre) {
  const tipo = extension(nombre);
  const contenido = await blob.arrayBuffer();
  let texto;
  if (tipo === 'pdf') texto = await textoDePdf(contenido);
  else if (tipo === 'docx') texto = await textoDeDocx(contenido);
  else throw new ErrorTextoCv('El análisis con IA solo lee CV en PDF o DOCX. Pide el CV en uno de esos formatos.');
  if (texto.length < 80) {
    throw new ErrorTextoCv('No se encontró texto en el CV. Puede ser una imagen escaneada, que la IA no puede leer.');
  }
  return texto;
}
