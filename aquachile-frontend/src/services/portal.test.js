import { describe, it, expect, vi, beforeEach } from 'vitest';
import { listarOfertasPublicas, obtenerOfertaPublica, postular } from './portal';

const { api } = vi.hoisted(() => ({ api: { apiFetch: vi.fn(async () => []) } }));
vi.mock('./api', () => api);

describe('services/portal', () => {
  beforeEach(() => api.apiFetch.mockClear());

  it('arma los filtros de la búsqueda pública', async () => {
    await listarOfertasPublicas({ busqueda: 'sala control', familiaCargo: 'Técnico B C', modalidad: 'REMOTA' });
    expect(api.apiFetch).toHaveBeenCalledWith('/public/ofertas?busqueda=sala+control&familiaCargo=T%C3%A9cnico+B+C&modalidad=REMOTA');
    await listarOfertasPublicas();
    expect(api.apiFetch).toHaveBeenLastCalledWith('/public/ofertas');
  });

  it('obtiene una oferta y envía la postulación como multipart', async () => {
    await obtenerOfertaPublica(3);
    expect(api.apiFetch).toHaveBeenCalledWith('/public/ofertas/3');
    const datos = new FormData();
    await postular(3, datos);
    expect(api.apiFetch).toHaveBeenLastCalledWith('/public/ofertas/3/postulaciones', { method: 'POST', body: datos });
  });
});
