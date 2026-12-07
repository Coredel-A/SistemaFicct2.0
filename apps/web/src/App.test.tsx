import { render, screen } from '@testing-library/react';
import { vi } from 'vitest';
import App from './App.tsx';

function mockFetch(response: Partial<Response> | Error) {
  const fn =
    response instanceof Error
      ? vi.fn().mockRejectedValue(response)
      : vi.fn().mockResolvedValue(response as Response);
  vi.stubGlobal('fetch', fn);
  return fn;
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('App (Incremento 0)', () => {
  it('muestra la API como disponible cuando el health check responde UP', async () => {
    const fetchMock = mockFetch({ ok: true, json: async () => ({ status: 'UP' }) });

    render(<App />);

    expect(await screen.findByText('Disponible')).toBeInTheDocument();
    expect(fetchMock).toHaveBeenCalledWith('/actuator/health', expect.anything());
  });

  it('muestra la API como no disponible cuando el health check responde con error', async () => {
    mockFetch({ ok: false, status: 503, json: async () => ({ status: 'DOWN' }) });

    render(<App />);

    expect(await screen.findByText('No disponible')).toBeInTheDocument();
  });

  it('muestra la API como no disponible cuando no hay conexión', async () => {
    mockFetch(new TypeError('Failed to fetch'));

    render(<App />);

    expect(await screen.findByText('No disponible')).toBeInTheDocument();
  });

  it('no presenta funciones de negocio', () => {
    mockFetch({ ok: true, json: async () => ({ status: 'UP' }) });

    render(<App />);

    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent(
      'Sistema de Gestión de la Dirección de Carrera',
    );
    expect(screen.queryByRole('form')).not.toBeInTheDocument();
  });
});
