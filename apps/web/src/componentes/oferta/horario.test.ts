import { advertencias, seCruzan, type GrupoHorario } from './horario.ts';

/** Advertencias consultivas de la oferta (MOD-06). Datos ficticios. */

const docente = { id: 1, nombreCompleto: 'Docente ficticio' };

function grupo(clave: string, sesiones: GrupoHorario['sesiones'], conDocente = true): GrupoHorario {
  return {
    clave,
    materiaSigla: `PRB-${clave}`,
    codigo: 'SA',
    docente: conDocente ? docente : null,
    sesiones,
  };
}

describe('horario de la oferta', () => {
  it('dos sesiones contiguas no se cruzan; superpuestas sí', () => {
    const a = { dia: 1, horaInicio: '07:00', horaFin: '08:30' };
    expect(seCruzan(a, { dia: 1, horaInicio: '08:30', horaFin: '10:00' })).toBe(false);
    expect(seCruzan(a, { dia: 1, horaInicio: '08:00', horaFin: '09:00' })).toBe(true);
    expect(seCruzan(a, { dia: 2, horaInicio: '07:00', horaFin: '08:30' })).toBe(false);
  });

  it('advierte cruces del docente, sesiones superpuestas y datos faltantes', () => {
    const avisos = advertencias([
      grupo('1', [{ dia: 1, horaInicio: '07:00', horaFin: '08:30' }]),
      grupo('2', [{ dia: 1, horaInicio: '08:00', horaFin: '09:30' }]),
      grupo('3', [], false),
      grupo('4', [
        { dia: 3, horaInicio: '10:00', horaFin: '11:00' },
        { dia: 3, horaInicio: '10:30', horaFin: '11:30' },
      ]),
    ]);
    const tipos = avisos.map((a) => a.tipo);
    expect(tipos).toContain('DOCENTE_SOLAPADO');
    expect(tipos).toContain('GRUPO_SIN_DOCENTE');
    expect(tipos).toContain('GRUPO_SIN_HORARIO');
    expect(tipos).toContain('SESIONES_SOLAPADAS');
    const cruce = avisos.find((a) => a.tipo === 'DOCENTE_SOLAPADO');
    expect(cruce?.grupos).toEqual(['1', '2']);
    expect(cruce?.mensaje).toContain('lunes de 08:00 a 08:30');
  });

  it('ignora sesiones incompletas o con fin anterior al inicio', () => {
    const avisos = advertencias([grupo('1', [{ dia: 1, horaInicio: '09:00', horaFin: '08:00' }])]);
    expect(avisos.map((a) => a.tipo)).toEqual(['GRUPO_SIN_HORARIO']);
  });
});
