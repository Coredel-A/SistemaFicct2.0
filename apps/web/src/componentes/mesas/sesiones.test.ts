import {
  choquesDe,
  nuevaSesion,
  ordenar,
  resumenEstados,
  revisar,
  type SesionEditable,
} from './sesiones.ts';

const ANA = { id: 5, nombreCompleto: 'Pérez Ficticio Ana' };
const LUIS = { id: 6, nombreCompleto: 'Gómez Prueba Luis' };
const SIGLAS = new Set(['PRB-101', 'PRB-201']);

const sesion = (cambio: Partial<SesionEditable> = {}): SesionEditable => ({
  ...nuevaSesion(),
  materiaSigla: 'PRB-101',
  fecha: '2026-12-14',
  horaInicio: '08:00',
  horaFin: '10:00',
  aula: 'Aula ficticia 1',
  docentes: [ANA],
  ...cambio,
});

const estados = (
  sesiones: SesionEditable[],
  opciones: { exigeHorario?: boolean; intento?: boolean } = {},
) =>
  [...revisar(sesiones, { exigeHorario: true, intento: false, siglas: SIGLAS, ...opciones })].map(
    ([, r]) => r.estado,
  );

describe('estado de cada sesión', () => {
  it('lo que falta queda pendiente y pasa a error solo tras intentar registrar', () => {
    const vacia = nuevaSesion();
    expect(estados([vacia])).toEqual(['PENDIENTE']);
    expect(estados([vacia], { intento: true })).toEqual(['ERROR']);
  });

  it('un dato no válido es un error desde que se escribe', () => {
    expect(estados([sesion({ horaFin: '08:00' })])).toEqual(['ERROR']);
    expect(estados([sesion({ materiaSigla: 'OTRA-1' })])).toEqual(['ERROR']);
  });

  it('sin docentes o sin aula avisa, pero no en el curso de verano', () => {
    const incompleta = sesion({ docentes: [], aula: '' });
    expect(estados([sesion()])).toEqual(['COMPLETA']);
    expect(estados([incompleta])).toEqual(['ADVERTENCIA']);
    expect(estados([incompleta], { exigeHorario: false })).toEqual(['COMPLETA']);
    const porDefinir = { ...nuevaSesion(), materiaSigla: 'PRB-101' };
    expect(estados([porDefinir], { exigeHorario: false })).toEqual(['COMPLETA']);
  });

  it('el resumen empieza por lo que requiere atención', () => {
    const r = revisar([sesion({ docentes: [LUIS], aula: 'B' }), nuevaSesion(), nuevaSesion()], {
      exigeHorario: true,
      intento: false,
    });
    expect(resumenEstados(r.values())).toBe('2 pendientes · 1 completa');
  });
});

describe('choques de horario dentro del registro', () => {
  const avisos = (a: SesionEditable, b: SesionEditable) => {
    const c = choquesDe([a, b]);
    return [c.get(a.clave), c.get(b.clave)];
  };

  it('avisa en las dos sesiones por docente y por aula, sin distinguir mayúsculas', () => {
    expect(
      avisos(sesion(), sesion({ horaInicio: '09:30', horaFin: '11:00', aula: 'AULA  ficticia 1' })),
    ).toEqual([
      ['Choca con el horario de la sesión 2: Pérez Ficticio Ana, aula «Aula ficticia 1».'],
      ['Choca con el horario de la sesión 1: Pérez Ficticio Ana, aula «Aula ficticia 1».'],
    ]);
  });

  it('no avisa si son seguidas, de otro día, de otros docentes y aulas, o sin horario', () => {
    const nada = [undefined, undefined];
    expect(avisos(sesion(), sesion({ horaInicio: '10:00', horaFin: '' }))).toEqual(nada);
    expect(avisos(sesion(), sesion({ fecha: '2026-12-15' }))).toEqual(nada);
    expect(avisos(sesion(), sesion({ docentes: [LUIS], aula: 'Otra' }))).toEqual(nada);
    expect(avisos(sesion({ fecha: '' }), sesion({ fecha: '' }))).toEqual(nada);
    expect(avisos(sesion({ aula: '' }), sesion({ aula: '', docentes: [] }))).toEqual(nada);
  });

  it('sin hora de fin compara el momento en que empieza', () => {
    const sinFin = sesion({ horaInicio: '09:00', horaFin: '' });
    expect(avisos(sesion(), sinFin)[0]).toHaveLength(1);
    expect(avisos(sinFin, sesion({ horaInicio: '09:00', horaFin: '' }))[0]).toHaveLength(1);
    expect(avisos(sinFin, sesion({ horaInicio: '09:30', horaFin: '10:00' }))[0]).toBeUndefined();
  });
});

it('ordena por fecha, hora y materia', () => {
  const a = sesion({ fecha: '2026-12-15' });
  const b = sesion({ horaInicio: '09:00' });
  const c = sesion({ materiaSigla: 'PRB-201' });
  const d = sesion();
  expect(ordenar([a, b, c, d]).map((s) => s.clave)).toEqual([d, c, b, a].map((s) => s.clave));
});
