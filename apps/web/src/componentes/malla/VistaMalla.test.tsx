import { act, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {
  disenarMalla,
  prerrequisitosPorMateria,
  relacionesUnicas,
  unirConY,
  type Caja,
  type Punto,
} from './disenoMalla.ts';
import type { Enlace, Malla, Nodo } from './modeloMalla.ts';
import VistaMalla from './VistaMalla.tsx';

/** Incremento 4, MOD-08: interacción y trazado de la malla. Datos ficticios. */

function materia(_id: number, sigla: string, semestre: number | null, electiva = false): Nodo {
  return {
    clave: sigla,
    sigla,
    nombre: `Materia ficticia ${sigla}`,
    semestre,
    electiva,
    grupoElectivo: null,
  };
}

const MATERIAS: Nodo[] = [
  materia(1, 'PRB-101', 1),
  materia(2, 'PRB-102', 1),
  materia(3, 'PRB-201', 2),
  materia(4, 'PRB-202', 2),
  materia(5, 'PRB-301', 3),
  materia(6, 'PRB-E01', null, true),
];

const RELACIONES: Enlace[] = [
  { origen: 'PRB-101', destino: 'PRB-201' },
  { origen: 'PRB-102', destino: 'PRB-201' },
  { origen: 'PRB-201', destino: 'PRB-301' },
  { origen: 'PRB-101', destino: 'PRB-301' },
  { origen: 'PRB-102', destino: 'PRB-202' },
];

function malla(materias = MATERIAS, relaciones = RELACIONES): Malla {
  return { materias, relaciones, semestres: null };
}

const lineas = (c: HTMLElement) => [...c.querySelectorAll<SVGPathElement>('path[data-relacion]')];
const estado = (c: HTMLElement, clave: string) =>
  c.querySelector(`path[data-relacion="${clave}"]`)?.getAttribute('data-estado');
const tarjeta = (sigla: string) =>
  within(screen.getByRole('group', { name: 'Diagrama de la malla por semestre' })).getByRole(
    'button',
    { name: new RegExp(`^${sigla}`) },
  );
const panel = () => screen.getByRole('complementary', { name: 'Detalle de la materia' });

/** Generador determinista para construir una malla grande sin datos reales. */
function aleatorio(semilla: number) {
  let s = semilla;
  return () => {
    s = (s * 1103515245 + 12345) % 2147483648;
    return s / 2147483648;
  };
}

function cruza(caja: Caja, a: { x: number; y: number }, b: { x: number; y: number }) {
  const e = 0.5;
  const [x1, x2] = [Math.min(a.x, b.x), Math.max(a.x, b.x)];
  const [y1, y2] = [Math.min(a.y, b.y), Math.max(a.y, b.y)];
  return (
    x2 > caja.x + e &&
    x1 < caja.x + caja.ancho - e &&
    y2 > caja.y + e &&
    y1 < caja.y + caja.alto - e
  );
}

describe('Incremento 4: trazado de la malla', () => {
  it('en una malla grande, cada relación se dibuja una vez y ninguna línea atraviesa tarjetas', () => {
    const azar = aleatorio(42);
    const materias: Nodo[] = [];
    for (let s = 1; s <= 12; s++) {
      for (let i = 0; i < 8; i++) materias.push(materia(materias.length + 1, `S${s}-${i}`, s));
    }
    for (let i = 0; i < 10; i++) materias.push(materia(materias.length + 1, `E-${i}`, null, true));
    const relaciones: Enlace[] = [];
    while (relaciones.length < 450) {
      const a = materias[Math.floor(azar() * materias.length)] as Nodo;
      const b = materias[Math.floor(azar() * materias.length)] as Nodo;
      relaciones.push({
        origen: a.sigla,
        destino: b.sigla,
      });
    }
    // Duplicado explícito: el mismo par registrado dos veces se dibuja una sola vez.
    relaciones.push({ ...(relaciones[0] as Enlace) });

    const diseno = disenarMalla(materias, relaciones);
    const unicas = relacionesUnicas(materias, relaciones);
    expect(diseno.conexiones).toHaveLength(unicas.length);
    expect(new Set(diseno.conexiones.map((c) => c.clave)).size).toBe(unicas.length);

    const cajas = [...diseno.tarjetas.values()];
    for (const c of diseno.conexiones) {
      const origen = diseno.tarjetas.get(c.origen) as Caja;
      const destino = diseno.tarjetas.get(c.destino) as Caja;
      const inicio = c.puntos[0] as Punto;
      const fin = c.puntos.at(-1) as Punto;
      expect(inicio.x).toBe(origen.x + origen.ancho);
      expect(fin.x).toBe(destino.x);
      for (let i = 1; i < c.puntos.length; i++) {
        const a = c.puntos[i - 1] as Punto;
        const b = c.puntos[i] as Punto;
        expect(a.x === b.x || a.y === b.y).toBe(true);
        for (const caja of cajas) expect(cruza(caja, a, b)).toBe(false);
        expect(Math.min(a.x, b.x)).toBeGreaterThanOrEqual(0);
        expect(Math.max(a.x, b.x)).toBeLessThanOrEqual(diseno.ancho);
        expect(Math.max(a.y, b.y)).toBeLessThanOrEqual(diseno.alto);
      }
    }
  });

  it('no dibuja líneas duplicadas aunque la versión repita un par', async () => {
    const conDuplicado = [...RELACIONES, { ...(RELACIONES[0] as Enlace) }];
    const { container } = render(<VistaMalla malla={malla(MATERIAS, conDuplicado)} />);
    expect(lineas(container)).toHaveLength(RELACIONES.length);
    // La tabla resume una fila por materia, sin repetir el par duplicado.
    await userEvent.setup().click(screen.getByRole('tab', { name: 'Prerrequisitos 3' }));
    expect(
      screen.getByRole('row', {
        name: /Materia ficticia PRB-101.*Materia ficticia PRB-201 y Materia ficticia PRB-301$/,
      }),
    ).toBeInTheDocument();
  });
});

describe('Incremento 4: interacción con la malla', () => {
  it('al hacer clic, la materia queda seleccionada, sus relaciones se resaltan y el panel muestra el detalle', async () => {
    const usuario = userEvent.setup();
    const { container } = render(<VistaMalla malla={malla()} />);
    expect(lineas(container).every((l) => l.getAttribute('data-estado') === 'normal')).toBe(true);

    await usuario.click(tarjeta('PRB-201'));
    expect(tarjeta('PRB-201')).toHaveAttribute('aria-pressed', 'true');
    expect(within(tarjeta('PRB-201')).getByText('Seleccionada')).toBeInTheDocument();
    expect(within(tarjeta('PRB-101')).getByText('Prerrequisito')).toBeInTheDocument();
    expect(within(tarjeta('PRB-301')).getByText('La requiere')).toBeInTheDocument();
    expect(tarjeta('PRB-202').className).toContain('malla-tarjeta--atenuada');

    expect(estado(container, 'PRB-101>PRB-201')).toBe('entrante');
    expect(estado(container, 'PRB-201>PRB-301')).toBe('saliente');
    expect(estado(container, 'PRB-102>PRB-202')).toBe('atenuada');

    const p = panel();
    expect(within(p).getByText('Materia ficticia PRB-201')).toBeInTheDocument();
    expect(within(p).getByText('2')).toBeInTheDocument();
    expect(within(p).getByText('Obligatoria')).toBeInTheDocument();
    const previos = within(p).getByRole('list', { name: 'Prerrequisitos' });
    expect(within(previos).getAllByRole('button')).toHaveLength(2);
    const siguientes = within(p).getByRole('list', { name: 'Es prerrequisito de' });
    expect(within(siguientes).getByRole('button', { name: /PRB-301/ })).toBeInTheDocument();

    // Ocultar las demás conexiones deja solo las de la seleccionada; luego se pueden volver a ver.
    await usuario.click(screen.getByRole('checkbox', { name: 'Conexiones' }));
    expect(
      lineas(container)
        .map((l) => l.getAttribute('data-relacion'))
        .sort(),
    ).toEqual(['PRB-101>PRB-201', 'PRB-102>PRB-201', 'PRB-201>PRB-301']);
    await usuario.click(screen.getByRole('button', { name: 'Quitar selección' }));
    expect(lineas(container)).toHaveLength(0);
    await usuario.click(screen.getByRole('checkbox', { name: 'Conexiones' }));
    expect(lineas(container)).toHaveLength(RELACIONES.length);
  });

  it('con teclado: Tab abre el detalle, los enlaces del panel navegan y Esc quita la selección', async () => {
    const usuario = userEvent.setup();
    render(<VistaMalla malla={malla()} />);

    tarjeta('PRB-101').focus();
    await waitFor(() => expect(within(panel()).getByText('PRB-101')).toBeInTheDocument());
    await usuario.tab();
    expect(tarjeta('PRB-102')).toHaveFocus();
    expect(within(panel()).getByText('Materia ficticia PRB-102')).toBeInTheDocument();

    await usuario.click(within(panel()).getByRole('button', { name: /PRB-202/ }));
    expect(tarjeta('PRB-202')).toHaveFocus();
    expect(tarjeta('PRB-202')).toHaveAttribute('aria-pressed', 'true');

    await usuario.keyboard('{Escape}');
    expect(tarjeta('PRB-202')).toHaveAttribute('aria-pressed', 'false');
    expect(screen.queryByRole('complementary')).not.toBeInTheDocument();
  });

  it('el tooltip del mouse es estable y se puede alcanzar; con toque no aparece pero se abre el detalle', async () => {
    const usuario = userEvent.setup();
    render(<VistaMalla malla={malla()} />);

    await usuario.hover(tarjeta('PRB-301'));
    const info = screen.getByRole('tooltip');
    expect(info).toHaveTextContent('Materia ficticia PRB-301');
    expect(info).toHaveTextContent('Semestre 3');
    expect(info).toHaveTextContent('Prerrequisitos: 2');
    expect(tarjeta('PRB-301')).toHaveAttribute('aria-describedby', info.id);

    // Del puntero a la tarjeta informativa: no desaparece.
    await usuario.unhover(tarjeta('PRB-301'));
    await usuario.hover(info);
    await act(() => new Promise((r) => setTimeout(r, 350)));
    expect(screen.getByRole('tooltip')).toBeInTheDocument();
    await usuario.unhover(info);
    await waitFor(() => expect(screen.queryByRole('tooltip')).not.toBeInTheDocument());

    fireEvent.pointerEnter(tarjeta('PRB-E01'), { pointerType: 'touch' });
    fireEvent.click(tarjeta('PRB-E01'));
    expect(screen.queryByRole('tooltip')).not.toBeInTheDocument();
    expect(within(panel()).getByText('Electiva')).toBeInTheDocument();
    expect(within(panel()).getByText('Sin semestre en la fuente')).toBeInTheDocument();
  });

  it('los controles de zoom cambian la escala y los filtros atenúan sin ocultar', async () => {
    const usuario = userEvent.setup();
    const { container } = render(<VistaMalla malla={malla()} />);
    const zoom = screen.getByRole('status', { name: 'Nivel de zoom' });
    expect(zoom).toHaveTextContent('100%');
    await usuario.click(screen.getByRole('button', { name: 'Acercar' }));
    expect(zoom).toHaveTextContent('110%');
    await usuario.click(screen.getByRole('button', { name: 'Alejar' }));
    await usuario.click(screen.getByRole('button', { name: 'Alejar' }));
    expect(zoom).toHaveTextContent('90%');
    await usuario.click(screen.getByRole('button', { name: 'Tamaño real' }));
    expect(zoom).toHaveTextContent('100%');

    await usuario.selectOptions(screen.getByLabelText('Resaltar'), 'Semestre 2');
    expect(screen.getByText(/2 materias coinciden/)).toBeInTheDocument();
    expect(tarjeta('PRB-101').className).toContain('malla-tarjeta--atenuada');
    expect(tarjeta('PRB-201').className).not.toContain('malla-tarjeta--atenuada');
    expect(lineas(container)).toHaveLength(RELACIONES.length);

    await usuario.selectOptions(screen.getByLabelText('Resaltar'), 'Electivas');
    await usuario.type(screen.getByLabelText('Buscar'), 'e01');
    expect(screen.getByText(/1 materia coincide/)).toBeInTheDocument();
    expect(tarjeta('PRB-E01').className).not.toContain('malla-tarjeta--atenuada');
  });
});

describe('Incremento 4: tabla de prerrequisitos por materia', () => {
  it('agrupa en una fila cada materia con las que la requieren, en el orden de la malla', () => {
    expect(prerrequisitosPorMateria(MATERIAS, RELACIONES)).toEqual([
      { materia: 'PRB-101', requeridaPor: ['PRB-201', 'PRB-301'] },
      { materia: 'PRB-102', requeridaPor: ['PRB-201', 'PRB-202'] },
      { materia: 'PRB-201', requeridaPor: ['PRB-301'] },
    ]);
    expect(unirConY(['A'])).toBe('A');
    expect(unirConY(['A', 'B'])).toBe('A y B');
    expect(unirConY(['A', 'B', 'C'])).toBe('A, B y C');
  });

  it('pagina la tabla de 20 en 20', async () => {
    const usuario = userEvent.setup();
    const muchas = Array.from({ length: 26 }, (_, i) =>
      materia(100 + i, `PRB-${String(i).padStart(3, '0')}`, 1),
    );
    const destino = materia(999, 'PRB-FIN', 2);
    const relaciones = muchas.map((m) => ({
      origen: m.sigla,
      destino: destino.sigla,
    }));
    render(<VistaMalla malla={malla([...muchas, destino], relaciones)} />);

    await usuario.click(screen.getByRole('tab', { name: 'Prerrequisitos 26' }));
    const tabla = screen.getByRole('table', { name: /^Materias que son prerrequisito ?\(26\)$/ });
    expect(within(tabla).getAllByRole('row')).toHaveLength(21);
    expect(screen.getByText(/1–20 de 26/)).toBeInTheDocument();
    await usuario.click(screen.getByRole('button', { name: 'Siguiente' }));
    expect(within(tabla).getAllByRole('row')).toHaveLength(7);
    expect(within(tabla).getByText('Materia ficticia PRB-025')).toBeInTheDocument();
  });
});

describe('Incremento 4: materias, áreas y borradores', () => {
  it('muestra un semestre a la vez y abre la materia en el diagrama', async () => {
    const usuario = userEvent.setup();
    render(<VistaMalla malla={malla()} />);
    await usuario.click(screen.getByRole('tab', { name: 'Materias 6' }));
    expect(screen.getByRole('table', { name: /^Semestre 1 ?\(2\)$/ })).toBeInTheDocument();
    await usuario.click(screen.getByRole('button', { name: 'Semestre 2: 2 materias' }));
    const tabla = screen.getByRole('table', { name: /^Semestre 2 ?\(2\)$/ });
    expect(within(tabla).getByText('PRB-101, PRB-102')).toBeInTheDocument();
    // Una versión registrada no ofrece acciones.
    expect(screen.queryByRole('button', { name: /Editar|Eliminar/ })).not.toBeInTheDocument();

    await usuario.click(within(tabla).getByRole('button', { name: /PRB-201/ }));
    expect(tarjeta('PRB-201')).toHaveAttribute('aria-pressed', 'true');
  });

  it('el color del área siempre va con su nombre y se puede resaltar por área o mención', async () => {
    const usuario = userEvent.setup();
    const [a, b, ...resto] = MATERIAS as [Nodo, Nodo, ...Nodo[]];
    render(
      <VistaMalla
        malla={malla([{ ...a, area: 'Área ficticia' }, { ...b, mencion: 'Mención uno' }, ...resto])}
      />,
    );
    expect(
      within(screen.getByRole('list', { name: 'Leyenda' })).getByText('Área ficticia'),
    ).toBeInTheDocument();
    expect(tarjeta('PRB-101').className).toContain('malla-area--1');
    await usuario.selectOptions(screen.getByLabelText('Resaltar'), 'Mención uno');
    expect(screen.getByText(/1 materia coincide/)).toBeInTheDocument();
    await usuario.click(tarjeta('PRB-101'));
    expect(within(panel()).getByText('Área ficticia')).toBeInTheDocument();
  });

  it('dos materias sin sigla se distinguen en el diagrama', () => {
    const { container } = render(
      <VistaMalla
        malla={malla(
          [
            { ...(MATERIAS[0] as Nodo), clave: 'a', sigla: '' },
            { ...(MATERIAS[2] as Nodo), clave: 'b', sigla: '', porComprobar: true },
          ],
          [{ origen: 'a', destino: 'b' }],
        )}
      />,
    );
    expect(screen.getAllByText('Sin sigla')).toHaveLength(2);
    expect(screen.getAllByText('Por comprobar')).not.toHaveLength(0);
    expect(lineas(container)).toHaveLength(1);
  });
});
