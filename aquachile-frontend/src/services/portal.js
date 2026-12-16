import { apiFetch } from './api';

// Llamadas del portal público de empleos: no llevan token de sesión.

export function listarOfertasPublicas({ busqueda, familiaCargo, modalidad, ubicacion } = {}) {
  const parametros = new URLSearchParams();
  if (busqueda) parametros.set('busqueda', busqueda);
  if (familiaCargo) parametros.set('familiaCargo', familiaCargo);
  if (modalidad) parametros.set('modalidad', modalidad);
  if (ubicacion) parametros.set('ubicacion', ubicacion);
  const consulta = parametros.toString();
  return apiFetch(`/public/ofertas${consulta ? `?${consulta}` : ''}`);
}

export function obtenerOfertaPublica(id) {
  return apiFetch(`/public/ofertas/${id}`);
}

// No se define Content-Type: el navegador lo arma con el límite (boundary) del multipart.
export function postular(id, formData) {
  return apiFetch(`/public/ofertas/${id}/postulaciones`, { method: 'POST', body: formData });
}
