import { fireEvent, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, it, expect, vi } from 'vitest';
import EntrevistaForm from './EntrevistaForm';

const candidato = { nombre: 'Felipe Rojas', correo: 'felipe@gmail.com' };

function renderForm(props = {}) {
  const onGuardar = vi.fn();
  render(<EntrevistaForm candidato={candidato} onGuardar={onGuardar} onCancelar={vi.fn()} {...props} />);
  return onGuardar;
}

describe('EntrevistaForm', () => {
  it('valida fecha, lugar presencial e invitados junto a cada campo', async () => {
    const user = userEvent.setup();
    const onGuardar = renderForm();
    await user.click(screen.getByRole('button', { name: 'Agendar' }));
    expect(screen.getByText('Indica la fecha y hora de la entrevista')).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText('Fecha y hora'), { target: { value: '2030-01-10T10:00' } });
    await user.selectOptions(screen.getByLabelText('Modalidad'), 'PRESENCIAL');
    await user.type(screen.getByLabelText('Participantes adicionales'), 'no-es-correo');
    await user.click(screen.getByRole('button', { name: 'Agendar' }));
    expect(screen.getByText('Indica el lugar de la entrevista')).toBeInTheDocument();
    expect(screen.getByText('"no-es-correo" no es un correo válido')).toBeInTheDocument();

    await user.clear(screen.getByLabelText('Participantes adicionales'));
    await user.type(screen.getByLabelText('Participantes adicionales'), 'jefe@aquachile.cl');
    await user.click(screen.getByRole('button', { name: 'Agendar' }));
    expect(screen.getByText(/cuentas @aquachile.cl son simuladas/)).toBeInTheDocument();

    await user.clear(screen.getByLabelText('Participantes adicionales'));
    await user.type(screen.getByLabelText('Participantes adicionales'), 'a@x.cl, b@x.cl, c@x.cl, d@x.cl, e@x.cl, f@x.cl');
    await user.click(screen.getByRole('button', { name: 'Agendar' }));
    expect(screen.getByText(/como máximo a 5/)).toBeInTheDocument();
    expect(onGuardar).not.toHaveBeenCalled();
  });

  it('envía una entrevista presencial con lugar e invitados sin repetir', async () => {
    const user = userEvent.setup();
    const onGuardar = renderForm();
    expect(screen.getByText(/Felipe Rojas/)).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText('Fecha y hora'), { target: { value: '2030-01-10T10:00' } });
    await user.selectOptions(screen.getByLabelText('Modalidad'), 'PRESENCIAL');
    await user.type(screen.getByLabelText('Lugar'), 'Planta Calbuco');
    await user.type(screen.getByLabelText('Participantes adicionales'), 'Ana@Gmail.com; ana@gmail.com');
    await user.click(screen.getByRole('button', { name: 'Agendar' }));
    expect(onGuardar).toHaveBeenCalledWith(expect.objectContaining({
      modalidad: 'PRESENCIAL', ubicacion: 'Planta Calbuco', invitados: ['ana@gmail.com'],
    }));
  });

  it('al reprogramar parte con los invitados guardados', () => {
    renderForm({ entrevista: { inicio: '2030-01-10T13:00:00Z', fin: '2030-01-10T14:00:00Z', modalidad: 'ONLINE', invitados: ['x@gmail.com'] } });
    expect(screen.getByLabelText('Participantes adicionales')).toHaveValue('x@gmail.com');
    expect(screen.getByRole('button', { name: 'Guardar nueva fecha' })).toBeInTheDocument();
  });
});
