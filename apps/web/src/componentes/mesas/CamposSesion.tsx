import type { MateriaMalla } from '../../api/malla.ts';
import { ETIQUETA_APLICA_A, type AplicaA } from '../../api/mesas.ts';
import BuscadorDocentes from '../BuscadorDocentes.tsx';
import { Campo } from '../comunes.tsx';
import { nombreDiaDe } from './fechas.ts';
import type { CampoSesion, Revision, SesionEditable } from './sesiones.ts';

const MAXIMO_DOCENTES = 5;

interface Props {
  sesion: SesionEditable;
  numero: number;
  revision: Revision;
  /** Ya se quiso registrar: los datos que faltan se señalan junto a su campo. */
  intento: boolean;
  exigeHorario: boolean;
  mallaElegida: boolean;
  materias?: MateriaMalla[];
  onCambiar: (cambio: Partial<SesionEditable>) => void;
}

/** Campos de una sesión: materia; cuándo; dónde y para quién; docentes. */
export default function CamposSesion({
  sesion: s,
  numero,
  revision,
  intento,
  exigeHorario,
  mallaElegida,
  materias,
  onCambiar,
}: Readonly<Props>) {
  const nombre = `sesión ${numero}`;
  const id = (campo: string) => `${s.clave}-${campo}`;

  function errorDe(campo: CampoSesion): string | undefined {
    const p = revision.problemas.find((x) => x.campo === campo && (intento || !x.falta));
    return p && p.texto.charAt(0).toUpperCase() + p.texto.slice(1);
  }

  /** Atributos comunes del control: nombre con su sesión y enlace con su error. */
  function control(campo: CampoSesion, texto: string) {
    const conError = errorDe(campo) !== undefined;
    return {
      id: id(campo),
      'aria-label': `${texto} de la ${nombre}`,
      'aria-invalid': conError || undefined,
      'aria-describedby': conError ? `${id(campo)}-error` : undefined,
    };
  }

  let sinElegir = 'Elija una materia';
  if (!materias) sinElegir = mallaElegida ? 'Cargando…' : 'Elija primero la versión de malla';
  const dia = nombreDiaDe(s.fecha);

  return (
    <div className="sesion-campos">
      <Campo id={id('materia')} etiqueta="Materia" error={errorDe('materia')}>
        <select
          {...control('materia', 'Materia')}
          value={s.materiaSigla}
          disabled={!materias}
          onChange={(e) => onCambiar({ materiaSigla: e.target.value })}
        >
          <option value="">{sinElegir}</option>
          {materias?.map((m) => (
            <option key={m.id} value={m.sigla}>
              {m.sigla} · {m.nombre}
            </option>
          ))}
        </select>
      </Campo>

      <div className="sesion-campos__fila sesion-campos__fila--horario">
        <Campo
          id={id('fecha')}
          etiqueta="Fecha"
          opcional={!exigeHorario}
          error={errorDe('fecha')}
          ayuda={dia && `Día: ${dia} (según la fecha)`}
        >
          <input
            {...control('fecha', 'Fecha')}
            type="date"
            value={s.fecha}
            onChange={(e) => onCambiar({ fecha: e.target.value })}
          />
        </Campo>
        <Campo
          id={id('inicio')}
          etiqueta="Hora de inicio"
          opcional={!exigeHorario}
          error={errorDe('inicio')}
        >
          <input
            {...control('inicio', 'Hora de inicio')}
            type="time"
            step={300}
            value={s.horaInicio}
            onChange={(e) => onCambiar({ horaInicio: e.target.value })}
          />
        </Campo>
        <Campo id={id('fin')} etiqueta="Hora de fin" opcional error={errorDe('fin')}>
          <input
            {...control('fin', 'Hora de fin')}
            type="time"
            step={300}
            value={s.horaFin}
            onChange={(e) => onCambiar({ horaFin: e.target.value })}
          />
        </Campo>
      </div>

      <div className="sesion-campos__fila sesion-campos__fila--lugar">
        <Campo id={id('aula')} etiqueta="Aula" opcional>
          <input
            id={id('aula')}
            maxLength={100}
            aria-label={`Aula de la ${nombre}`}
            value={s.aula}
            onChange={(e) => onCambiar({ aula: e.target.value })}
          />
        </Campo>
        <fieldset className="campo campo--grupo">
          <legend>Dirigida a</legend>
          <div className="opciones-en-linea">
            {(['TODOS', 'REPITENTES'] as AplicaA[]).map((valor) => (
              <label key={valor} className="casilla">
                <input
                  type="radio"
                  name={id('aplica')}
                  aria-label={`${ETIQUETA_APLICA_A[valor]} en la ${nombre}`}
                  checked={s.aplicaA === valor}
                  onChange={() => onCambiar({ aplicaA: valor })}
                />
                {ETIQUETA_APLICA_A[valor]}
              </label>
            ))}
          </div>
        </fieldset>
      </div>

      <div className="campo">
        <p className="sesion-campos__titulo">
          Docentes <span className="campo__opcional">(opcional)</span>
          <span className="campo__ayuda">
            {s.docentes.length} de {MAXIMO_DOCENTES}
          </span>
        </p>
        <BuscadorDocentes
          elegidos={s.docentes}
          onCambiar={(docentes) => onCambiar({ docentes })}
          etiqueta={`Docentes de la ${nombre}`}
          maximo={MAXIMO_DOCENTES}
        />
      </div>
    </div>
  );
}
