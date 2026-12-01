import { describe, it, expect } from 'vitest';
import { formatearSueldo, haceCuanto, lineas } from './formato';

describe('formato', () => {
  it('formatea un rango de sueldo en pesos chilenos', () => {
    expect(formatearSueldo(950000, 1150000)).toMatch(/950\.000.*1\.150\.000/);
  });

  it('formatea un sueldo fijo y no muestra nada sin sueldo', () => {
    expect(formatearSueldo(2200000, null)).toMatch(/^\$\s?2\.200\.000$/);
    expect(formatearSueldo(null, null)).toBe('');
  });

  it('separa un texto en líneas sin las vacías', () => {
    expect(lineas('  Uno \n\n Dos\n')).toEqual(['Uno', 'Dos']);
    expect(lineas(null)).toEqual([]);
  });

  it('dice hace cuánto se publicó', () => {
    const ahora = new Date('2026-11-30T12:00:00Z');
    expect(haceCuanto('2026-11-30T08:00:00Z', ahora)).toBe('Publicada hoy');
    expect(haceCuanto('2026-11-29T08:00:00Z', ahora)).toBe('Publicada ayer');
    expect(haceCuanto('2026-11-25T08:00:00Z', ahora)).toBe('Publicada hace 5 días');
    expect(haceCuanto(null, ahora)).toBe('');
  });
});
