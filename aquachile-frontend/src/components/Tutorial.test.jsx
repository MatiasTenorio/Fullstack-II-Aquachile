import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import Tutorial from './Tutorial';

describe('Tutorial', () => {
  beforeEach(() => localStorage.clear());

  it('se muestra la primera vez, avanza, retrocede y se recuerda al terminar', async () => {
    const user = userEvent.setup();
    const { unmount } = render(<Tutorial rol="JEFATURA" />);
    expect(screen.getByRole('dialog')).toHaveTextContent('Paso 1 de 3');
    await user.click(screen.getByRole('button', { name: 'Siguiente' }));
    expect(screen.getByRole('heading', { name: 'Panel de gestión' })).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Anterior' }));
    expect(screen.getByRole('heading', { name: 'Bienvenida' })).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Siguiente' }));
    await user.click(screen.getByRole('button', { name: 'Siguiente' }));
    await user.click(screen.getByRole('button', { name: 'Comenzar' }));
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    unmount();
    render(<Tutorial rol="JEFATURA" />);
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  });

  it('se vuelve a abrir con el botón y se puede saltar', async () => {
    localStorage.setItem('aquachile.tutorial.PROFESIONAL_EVALUADOR', 'visto');
    const onCerrar = vi.fn();
    const user = userEvent.setup();
    const { rerender } = render(<Tutorial rol="PROFESIONAL_EVALUADOR" abierto={false} onCerrar={onCerrar} />);
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    rerender(<Tutorial rol="PROFESIONAL_EVALUADOR" abierto onCerrar={onCerrar} />);
    expect(screen.getByText(/Google Calendar/)).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Saltar' }));
    expect(onCerrar).toHaveBeenCalled();
  });

  it('no muestra nada para un rol sin recorrido', () => {
    render(<Tutorial rol="OTRO" abierto />);
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  });
});
