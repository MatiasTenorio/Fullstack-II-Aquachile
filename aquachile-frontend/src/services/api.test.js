import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { API_URL, ApiError, apiFetch, descargarArchivo, guardarArchivo } from './api';

function respuesta({ ok = true, status = 200, json, blob, headers = {} } = {}) {
  return {
    ok,
    status,
    json: json ?? (async () => { throw new Error('sin json'); }),
    blob: async () => blob ?? new Blob(['x']),
    headers: { get: (nombre) => headers[nombre] ?? null },
  };
}

describe('services/api', () => {
  beforeEach(() => {
    global.fetch = vi.fn();
  });
  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('envía el token y devuelve el JSON de la respuesta', async () => {
    fetch.mockResolvedValue(respuesta({ json: async () => ({ id: 1 }) }));
    expect(await apiFetch('/solicitudes', { token: 'abc', headers: { 'X-Prueba': '1' } })).toEqual({ id: 1 });
    expect(fetch).toHaveBeenCalledWith(`${API_URL}/solicitudes`, {
      headers: { Authorization: 'Bearer abc', 'X-Prueba': '1' },
    });
  });

  it('sin token no agrega Authorization y una respuesta 204 devuelve null', async () => {
    fetch.mockResolvedValue(respuesta({ status: 204 }));
    expect(await apiFetch('/ofertas/1', { method: 'DELETE' })).toBeNull();
    expect(fetch.mock.calls[0][1].headers).toEqual({});
  });

  it('usa el mensaje y los campos del backend cuando hay error', async () => {
    fetch.mockResolvedValue(respuesta({ ok: false, status: 400, json: async () => ({ mensaje: 'Hay campos invalidos', campos: { nombre: 'Obligatorio' } }) }));
    const error = await apiFetch('/candidatos').catch((e) => e);
    expect(error).toBeInstanceOf(ApiError);
    expect(error.message).toBe('Hay campos invalidos');
    expect(error.campos).toEqual({ nombre: 'Obligatorio' });
    expect(error.status).toBe(400);
  });

  it.each([
    [401, 'Tu sesión no es válida o expiró.'],
    [403, 'No tienes permiso para realizar esta acción.'],
    [404, 'No se encontró lo que buscabas.'],
    [413, 'El archivo supera el tamaño máximo permitido (5 MB).'],
    [503, 'Ocurrió un problema en el servidor. Intenta nuevamente más tarde.'],
    [409, 'No se pudo completar la solicitud.'],
  ])('sin cuerpo JSON explica el error %i', async (status, mensaje) => {
    fetch.mockResolvedValue(respuesta({ ok: false, status }));
    await expect(apiFetch('/x')).rejects.toMatchObject({ status, message: mensaje, campos: {} });
  });

  it('avisa cuando no hay conexión con el servidor', async () => {
    fetch.mockRejectedValue(new TypeError('Failed to fetch'));
    await expect(apiFetch('/x')).rejects.toMatchObject({ status: 0, message: 'No se pudo conectar con el servidor. Verifica tu conexión.' });
  });

  it('descarga un archivo y toma su nombre de Content-Disposition', async () => {
    fetch.mockResolvedValueOnce(respuesta({ headers: { 'Content-Disposition': "attachment; filename*=UTF-8''Informe%20Pe%C3%B1a.pdf" } }));
    expect((await descargarArchivo('/a', { token: 't' })).nombre).toBe('Informe Peña.pdf');
    fetch.mockResolvedValueOnce(respuesta({ headers: { 'Content-Disposition': "attachment; filename*=UTF-8''%E0%A4%A; filename=\"CV-1.docx\"" } }));
    expect((await descargarArchivo('/a')).nombre).toBe('CV-1.docx');
    fetch.mockResolvedValueOnce(respuesta({ headers: { 'Content-Disposition': 'inline' } }));
    expect((await descargarArchivo('/a')).nombre).toBe('cv');
    fetch.mockResolvedValueOnce(respuesta());
    expect((await descargarArchivo('/a')).nombre).toBe('cv');
  });

  it('una descarga con error lanza ApiError', async () => {
    fetch.mockResolvedValue(respuesta({ ok: false, status: 404, json: async () => ({ mensaje: 'La solicitud no tiene CV adjunto' }) }));
    await expect(descargarArchivo('/a')).rejects.toMatchObject({ message: 'La solicitud no tiene CV adjunto' });
  });

  it('guarda un archivo en el equipo con un enlace temporal', () => {
    global.URL.createObjectURL = vi.fn(() => 'blob:local');
    global.URL.revokeObjectURL = vi.fn();
    const click = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => {});
    guardarArchivo(new Blob(['x']), 'cv.pdf');
    expect(click).toHaveBeenCalled();
    expect(URL.revokeObjectURL).toHaveBeenCalledWith('blob:local');
    expect(document.querySelector('a[download]')).toBeNull();
  });
});
