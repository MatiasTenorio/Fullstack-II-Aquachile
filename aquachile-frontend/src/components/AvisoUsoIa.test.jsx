import { render, screen } from '@testing-library/react';
import { describe, it, expect } from 'vitest';
import AvisoUsoIa from './AvisoUsoIa';

describe('AvisoUsoIa', () => {
  it('no muestra nada sin uso o con uso normal', () => {
    const { container, rerender } = render(<AvisoUsoIa uso={null} />);
    expect(container).toBeEmptyDOMElement();
    rerender(<AvisoUsoIa uso={{ nivel: 'NORMAL', porcentaje: 30 }} />);
    expect(container).toBeEmptyDOMElement();
  });

  it('avisa cuando queda poco', () => {
    render(<AvisoUsoIa uso={{ nivel: 'ALTO', porcentaje: 92 }} className="mb-2" />);
    const aviso = screen.getByRole('status');
    expect(aviso).toHaveTextContent('Queda poco uso de IA por hoy');
    expect(aviso).toHaveTextContent('92%');
    expect(aviso).toHaveClass('alert-warning', 'mb-2');
  });

  it('indica la hora en que vuelve cuando se agotó', () => {
    render(<AvisoUsoIa uso={{ nivel: 'AGOTADO', porcentaje: 100, disponibleDesde: '2026-12-03T18:30:00Z' }} />);
    expect(screen.getByRole('status')).toHaveTextContent(/cerca de las \d{1,2}:30/);
  });

  it('sin hora conocida dice que vuelve más tarde', () => {
    render(<AvisoUsoIa uso={{ nivel: 'AGOTADO', porcentaje: 100, disponibleDesde: null }} />);
    expect(screen.getByRole('status')).toHaveTextContent('Vuelve a estar disponible más tarde.');
  });
});
