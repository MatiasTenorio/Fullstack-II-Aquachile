// Formatos para mostrar los datos de las ofertas.

const PESOS = new Intl.NumberFormat('es-CL', { style: 'currency', currency: 'CLP', maximumFractionDigits: 0 });

// "$950.000 - $1.150.000" o "$2.200.000" si el sueldo es un monto fijo.
export function formatearSueldo(minimo, maximo) {
  if (minimo == null) return '';
  return maximo ? `${PESOS.format(minimo)} - ${PESOS.format(maximo)}` : PESOS.format(minimo);
}

// Texto escrito "un elemento por línea" -> lista sin líneas vacías.
export function lineas(texto) {
  return (texto ?? '').split('\n').map((l) => l.trim()).filter(Boolean);
}

// "Publicada hoy", "Publicada hace 3 días".
export function haceCuanto(instante, ahora = new Date()) {
  if (!instante) return '';
  const dias = Math.floor((ahora - new Date(instante)) / 86400000);
  if (dias <= 0) return 'Publicada hoy';
  if (dias === 1) return 'Publicada ayer';
  return `Publicada hace ${dias} días`;
}
