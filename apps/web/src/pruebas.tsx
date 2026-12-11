import { render } from '@testing-library/react';
import type { ReactElement } from 'react';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { Notificaciones } from './componentes/Notificaciones.tsx';

/**
 * Renderiza una pantalla dentro de un enrutador en memoria, como la monta el panel, para probar
 * módulos que navegan con direcciones propias. `ruta` es la dirección inicial.
 */
export function renderConRuta(ui: ReactElement, ruta = '/') {
  const enrutador = createMemoryRouter(
    [{ path: '*', element: <Notificaciones>{ui}</Notificaciones> }],
    { initialEntries: [ruta] },
  );
  return { ...render(<RouterProvider router={enrutador} />), enrutador };
}
