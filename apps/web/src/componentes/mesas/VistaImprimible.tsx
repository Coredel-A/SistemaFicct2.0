import { ETIQUETA_APLICA_A } from '../../api/mesas.ts';
import type { EstadoPlan } from '../../api/planificacion.ts';
import { fecha } from '../../formato.ts';
import { hora } from '../oferta/horario.ts';
import { nombreDiaDe } from './fechas.ts';
import type { DatosImprimibles } from './imprimible.ts';

const MARCA: Record<EstadoPlan, string> = {
  BORRADOR: 'Borrador para revisión',
  EN_ESPERA: 'Propuesta en espera de aprobación',
  ACEPTADO: 'Plan aceptado',
  OBSERVADO: 'Plan observado',
  RECHAZADO: 'Plan rechazado',
  EN_CURSO: 'Plan en curso',
  CERRADO: 'Plan cerrado',
};

/**
 * Vista previa imprimible de una mesa examinadora, mesa extraordinaria o curso de verano (MOD-07;
 * RF-19, CU-19). Es para revisión humana: no imita una plantilla institucional ni
 * genera números oficiales. El día de la semana se deriva de la fecha.
 */
export default function VistaImprimible({
  datos,
  resaltada,
}: Readonly<{
  datos: DatosImprimibles;
  /** Clave de la sesión que se está editando. */
  resaltada?: string;
}>) {
  const titulo = `${datos.tipoNombre} · periodo ${datos.periodo || '—'}`;
  return (
    <article className="vista-imprimible" aria-label={titulo}>
      <p className="vista-imprimible__marca" role="note">
        {MARCA[datos.estado]} — no es un comunicado oficial
      </p>
      <h2>{titulo}</h2>
      <p className="vista-imprimible__datos">
        {datos.carreraNombre || '—'} ·{' '}
        {datos.version === null ? 'sin registrar' : `versión ${datos.version}`}
        {datos.documento !== null && ` · autorizado por: ${datos.documento}`}
      </p>

      <table className="vista-imprimible__tabla">
        <caption className="solo-lector">Sesiones</caption>
        <thead>
          <tr>
            <th scope="col">N.º</th>
            <th scope="col">Sigla</th>
            <th scope="col">Materia</th>
            <th scope="col">Docente(s)</th>
            <th scope="col">Día</th>
            <th scope="col">Fecha</th>
            <th scope="col">Hora</th>
            <th scope="col">Aula</th>
            <th scope="col">Dirigida a</th>
          </tr>
        </thead>
        <tbody>
          {datos.sesiones.length === 0 && (
            <tr>
              <td colSpan={9} className="tabla__vacia">
                No hay sesiones.
              </td>
            </tr>
          )}
          {datos.sesiones.map((s, i) => (
            <tr key={s.clave} aria-current={s.clave === resaltada ? 'true' : undefined}>
              <td>{i + 1}</td>
              <td>{s.materiaSigla}</td>
              <td>{s.materiaNombre}</td>
              <td>{s.docentes.length === 0 ? '—' : s.docentes.join('; ')}</td>
              <td>{nombreDiaDe(s.fecha ?? '') || '—'}</td>
              <td>{s.fecha ? fecha(s.fecha) : '—'}</td>
              <td>
                {s.horaInicio ? hora(s.horaInicio) : '—'}
                {s.horaFin ? `–${hora(s.horaFin)}` : ''}
              </td>
              <td>{s.aula ?? '—'}</td>
              <td>{ETIQUETA_APLICA_A[s.aplicaA]}</td>
            </tr>
          ))}
        </tbody>
      </table>

      <footer className="vista-imprimible__pie">
        <p>
          «N.º» es la posición de la sesión en esta lista, no un correlativo institucional.
          «Dirigida a» se muestra como fue indicado; el sistema no determina quién puede
          inscribirse. La inscripción se realiza en CPD.
        </p>
      </footer>
    </article>
  );
}
