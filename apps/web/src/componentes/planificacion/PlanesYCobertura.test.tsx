import { renderConRuta } from '../../pruebas.tsx';
import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { vi } from 'vitest';
import type { CartaMesa } from '../../api/cartas.ts';
import type { Cobertura, DetalleCobertura } from '../../api/cobertura.ts';
import type { CambioEstadoPlan, EstadoPlan } from '../../api/planificacion.ts';
import { paginaDe } from '../../paginaDePrueba.ts';
import ModuloCobertura from '../cobertura/ModuloCobertura.tsx';
import CartasEstudiantes from '../mesas/CartasEstudiantes.tsx';
import EstadoDelPlan from './EstadoDelPlan.tsx';

/** Incremento 4: estados de los planes, cartas de estudiantes y cobertura docente. */

function simularApi(rutas: Record<string, () => { status: number; body?: unknown }>) {
  const llamadas: { clave: string; init?: RequestInit }[] = [];
  vi.stubGlobal(
    'fetch',
    vi.fn(async (url: string, init?: RequestInit) => {
      const clave = `${init?.method ?? 'GET'} ${url}`;
      llamadas.push({ clave, init });
      if (clave === 'GET /api/auth/csrf') {
        document.cookie = 'XSRF-TOKEN=token-de-prueba';
        return new Response(null, { status: 204 });
      }
      const { status, body } = rutas[clave]?.() ?? { status: 404, body: { codigo: 'NO_SIMULADA' } };
      return new Response(JSON.stringify(body), {
        status,
        headers: { 'Content-Type': 'application/json' },
      });
    }),
  );
  return llamadas;
}

async function datosEnviados(init?: RequestInit): Promise<unknown> {
  return JSON.parse(await ((init?.body as FormData).get('datos') as Blob).text());
}

const PERSONA = { id: 1, nombreCompleto: 'Persona ficticia' };
const PDF = new File(['%PDF-1.4 ficticio'], 'ficticio.pdf', { type: 'application/pdf' });

beforeEach(() => {
  document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT';
});

afterEach(() => {
  vi.unstubAllGlobals();
});

function plan(estado: EstadoPlan, puedeCambiar: boolean, cambios: CambioEstadoPlan[] = []) {
  const onCambiar = vi.fn(async () => {});
  renderConRuta(
    <EstadoDelPlan
      estado={estado}
      cambios={cambios}
      rutaDocumento={(id) => `/doc/${id}`}
      puedeCambiar={puedeCambiar}
      onCambiar={onCambiar}
      onSesionTerminada={vi.fn()}
    />,
  );
  return onCambiar;
}

describe('estado de un plan', () => {
  it('un borrador se envía a aprobación', async () => {
    const onCambiar = plan('BORRADOR', true);
    await userEvent.click(screen.getByRole('button', { name: 'Enviar a aprobación' }));
    expect(onCambiar).toHaveBeenCalledWith({ estado: 'EN_ESPERA', observacion: null }, undefined);
  });

  it('aceptar exige el PDF y observar exige indicar qué cambiar', async () => {
    const usuario = userEvent.setup();
    const onCambiar = plan('EN_ESPERA', true);
    await usuario.click(screen.getByRole('button', { name: 'Registrar respuesta' }));
    expect(screen.getByText(/Adjunte en PDF la respuesta/)).toBeInTheDocument();
    await usuario.selectOptions(screen.getByLabelText('Respuesta recibida'), 'OBSERVADO');
    await usuario.click(screen.getByRole('button', { name: 'Registrar respuesta' }));
    expect(onCambiar).not.toHaveBeenCalled();
    await usuario.type(screen.getByLabelText('Qué indicaron'), 'Cambiar la fecha');
    await usuario.click(screen.getByRole('button', { name: 'Registrar respuesta' }));
    expect(onCambiar).toHaveBeenLastCalledWith(
      { estado: 'OBSERVADO', observacion: 'Cambiar la fecha' },
      undefined,
    );
  });

  it('aceptado muestra la respuesta y no ofrece más cambios', () => {
    plan('ACEPTADO', true, [
      {
        estado: 'ACEPTADO',
        observacion: null,
        documento: { id: 9, nombre: 'respuesta.pdf', tamanoBytes: 10 },
        registradoEn: '2026-12-11T12:00:00Z',
        registradoPor: PERSONA,
      },
    ]);
    expect(screen.getByRole('link', { name: 'respuesta.pdf' })).toHaveAttribute('href', '/doc/9');
    expect(screen.queryByRole('button')).not.toBeInTheDocument();
  });

  it('quien solo consulta no ve acciones', () => {
    plan('EN_ESPERA', false);
    expect(screen.queryByRole('button')).not.toBeInTheDocument();
  });
});

describe('cartas de estudiantes', () => {
  const CARTA: CartaMesa = {
    id: 3,
    estudianteNombre: 'Estudiante ficticio',
    estudianteRegistro: '000000001',
    fecha: '2026-12-10',
    documento: { id: 8, nombre: 'carta.pdf', tamanoBytes: 10 },
    registradoEn: '2026-12-11T12:00:00Z',
    registradoPor: PERSONA,
  };

  it('se registra una carta con su PDF y se prepara la lista para CPD', async () => {
    const usuario = userEvent.setup();
    const llamadas = simularApi({
      'GET /api/cartas-mesa?pagina=0&tamano=20': () => ({ status: 200, body: paginaDe([CARTA]) }),
      'GET /api/cartas-mesa?pagina=0&tamano=100': () => ({
        status: 200,
        body: paginaDe([CARTA], 100),
      }),
      'POST /api/cartas-mesa': () => ({ status: 201, body: CARTA }),
    });
    renderConRuta(<CartasEstudiantes puedeRegistrar onSesionTerminada={vi.fn()} />);
    await usuario.click(await screen.findByRole('button', { name: 'Registrar carta' }));
    await usuario.type(screen.getByLabelText('Nombre del estudiante'), 'Estudiante ficticio');
    await usuario.type(screen.getByLabelText('Registro'), '000000001');
    await usuario.type(screen.getByLabelText('Fecha de la carta'), '2026-12-10');
    await usuario.click(screen.getByRole('button', { name: 'Guardar carta' }));
    expect(screen.getByText('Adjunte la carta en PDF.')).toBeInTheDocument();
    await usuario.upload(screen.getByLabelText('Carta en PDF'), PDF);
    await usuario.click(screen.getByRole('button', { name: 'Guardar carta' }));
    await screen.findByRole('button', { name: 'Registrar carta' });
    const envio = llamadas.find((l) => l.clave === 'POST /api/cartas-mesa');
    expect(await datosEnviados(envio?.init)).toEqual({
      estudianteNombre: 'Estudiante ficticio',
      estudianteRegistro: '000000001',
      fecha: '2026-12-10',
    });

    await usuario.click(screen.getByRole('button', { name: 'Lista para CPD' }));
    const lista = await screen.findByRole('article');
    expect(within(lista).getByRole('cell', { name: '000000001' })).toBeInTheDocument();
  });
});

describe('cobertura docente', () => {
  const COBERTURA: Cobertura = {
    id: 4,
    tipo: 'SUPLENCIA',
    estado: 'PROPUESTO',
    grupo: {
      id: 11,
      ofertaId: 9,
      carreraCodigo: 'PRB',
      periodo: '1-2027',
      ofertaNumero: 1,
      materiaSigla: 'PRB-101',
      materiaNombre: 'Materia uno',
      codigo: 'SA',
    },
    docenteAusente: { id: 5, nombreCompleto: 'Docente ausente' },
    reemplazo: { id: 6, nombreCompleto: 'Docente reemplazo' },
    desde: '2027-02-01',
    hasta: null,
    nota: null,
    registradoEn: '2026-12-11T12:00:00Z',
    registradoPor: PERSONA,
    advertencias: [{ tipo: 'CHOQUE_HORARIO', mensaje: 'Cruce ficticio.' }],
  };
  const DETALLE: DetalleCobertura = { cobertura: COBERTURA, cambios: [], aviso: 'Aviso ficticio.' };
  const RUTAS = {
    'GET /api/coberturas?pagina=0&tamano=20': () => ({ status: 200, body: paginaDe([COBERTURA]) }),
    'GET /api/coberturas/4': () => ({ status: 200, body: DETALLE }),
  };

  it('muestra las advertencias y designa solo con la resolución', async () => {
    const usuario = userEvent.setup();
    const llamadas = simularApi({
      ...RUTAS,
      'POST /api/coberturas/4/estado': () => ({
        status: 201,
        body: { ...DETALLE, cobertura: { ...COBERTURA, estado: 'DESIGNADO' } },
      }),
    });
    renderConRuta(<ModuloCobertura puedeRegistrar onSesionTerminada={vi.fn()} />);
    expect(await screen.findByText('Cruce ficticio.')).toBeInTheDocument();
    await usuario.click(screen.getByRole('link', { name: 'PRB-101 · grupo SA' }));
    await usuario.click(await screen.findByRole('button', { name: 'Cambiar el estado' }));
    await usuario.click(screen.getByRole('button', { name: 'Guardar' }));
    expect(screen.getByText('Adjunte la resolución en PDF.')).toBeInTheDocument();
    await usuario.upload(screen.getByLabelText('Resolución en PDF'), PDF);
    await usuario.click(screen.getByRole('button', { name: 'Guardar' }));
    expect(await screen.findByText('Designado')).toBeInTheDocument();
    const envio = llamadas.find((l) => l.clave === 'POST /api/coberturas/4/estado');
    expect(await datosEnviados(envio?.init)).toEqual({
      estado: 'DESIGNADO',
      reemplazoId: null,
      observacion: null,
    });
  });

  it('quien solo consulta no registra ni cambia estados', async () => {
    simularApi(RUTAS);
    renderConRuta(<ModuloCobertura puedeRegistrar={false} onSesionTerminada={vi.fn()} />);
    await userEvent.click(await screen.findByRole('link', { name: /PRB-101/ }));
    await screen.findByText('Aviso ficticio.');
    expect(screen.queryByRole('button', { name: 'Cambiar el estado' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Guardar' })).not.toBeInTheDocument();
  });
});
