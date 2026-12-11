import { diaSemanaDe, nombreDiaDe } from './fechas.ts';

/** Incremento 4, MOD-07: el día de la semana se deriva de la fecha. */
describe('día de la semana derivado de la fecha', () => {
  it('calcula el día ISO sin desplazamiento por zona horaria', () => {
    expect(diaSemanaDe('2026-12-14')).toBe(1);
    expect(diaSemanaDe('2026-12-19')).toBe(6);
    expect(diaSemanaDe('2026-12-20')).toBe(7);
    expect(diaSemanaDe('2027-01-01')).toBe(5);
    expect(nombreDiaDe('2026-12-16')).toBe('miércoles');
  });

  it('no inventa un día para fechas inválidas o vacías', () => {
    expect(diaSemanaDe('2026-02-30')).toBeNull();
    expect(diaSemanaDe('14/12/2026')).toBeNull();
    expect(diaSemanaDe('')).toBeNull();
    expect(nombreDiaDe('')).toBe('');
  });
});
