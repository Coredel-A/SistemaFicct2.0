import { useState } from 'react';
import type { MateriaBorrador } from '../../api/malla.ts';
import CajonFormulario from '../CajonFormulario.tsx';
import { Campo } from '../comunes.tsx';
import type { ErrorMostrado } from '../useManejoErrores.ts';
import { agruparColumnas } from './disenoMalla.ts';
import { nombreDe, siglaDe, valoresDe } from './modeloMalla.ts';

interface Props {
  materia: MateriaBorrador;
  /** Todas las del borrador: de ahí salen los prerrequisitos, las áreas y las menciones. */
  materias: MateriaBorrador[];
  semestres: number;
  ocupado: boolean;
  error?: ErrorMostrado;
  onGuardar: (m: MateriaBorrador) => void;
  onCerrar: () => void;
}

/** Alta o edición de una materia del borrador, una a la vez (estándares §4.5). */
export default function FormularioMateria({
  materia,
  materias,
  semestres,
  ocupado,
  error,
  onGuardar,
  onCerrar,
}: Readonly<Props>) {
  const [m, setM] = useState(materia);
  const nueva = !materias.some((o) => o.clave === materia.clave);
  const cambiar = (cambio: Partial<MateriaBorrador>) =>
    setM((previa) => ({ ...previa, ...cambio }));
  const texto = (v: string | null) => v?.trim() || null;

  const elegidas = m.prerrequisitos
    .map((p) => materias.find((o) => o.clave === p.clave))
    .filter((o): o is MateriaBorrador => o !== undefined);
  const grupos = agruparColumnas(
    materias.filter((o) => o.clave !== m.clave && !elegidas.includes(o)),
  );
  const opcionesSemestre = Array.from(
    { length: Math.max(semestres, m.semestre ?? 0) },
    (_, i) => i + 1,
  );

  return (
    <CajonFormulario
      titulo={nueva ? 'Agregar materia' : 'Editar materia'}
      subtitulo={
        materia.porComprobar
          ? 'Se leyó de un archivo. Al guardarla queda comprobada.'
          : 'Puede dejar datos pendientes y completarlos antes de registrar la versión.'
      }
      sucio={JSON.stringify(m) !== JSON.stringify(materia)}
      ocupado={ocupado}
      error={error}
      textoEnviar="Guardar materia"
      onEnviar={() =>
        onGuardar({
          ...m,
          sigla: m.sigla.trim(),
          nombre: m.nombre.trim(),
          grupoElectivo: m.electiva ? texto(m.grupoElectivo) : null,
          area: texto(m.area),
          mencion: texto(m.mencion),
          porComprobar: false,
        })
      }
      onCerrar={onCerrar}
    >
      <div className="rejilla-campos">
        <Campo id="materia-sigla" etiqueta="Sigla" opcional>
          <input
            id="materia-sigla"
            maxLength={20}
            value={m.sigla}
            onChange={(e) => cambiar({ sigla: e.target.value })}
          />
        </Campo>
        <Campo id="materia-semestre" etiqueta="Semestre">
          <select
            id="materia-semestre"
            value={m.semestre ?? ''}
            onChange={(e) =>
              cambiar({ semestre: e.target.value === '' ? null : Number(e.target.value) })
            }
          >
            <option value="">Sin semestre</option>
            {opcionesSemestre.map((s) => (
              <option key={s} value={s}>
                {s}
              </option>
            ))}
          </select>
        </Campo>
      </div>
      <Campo id="materia-nombre" etiqueta="Nombre">
        <input
          id="materia-nombre"
          required
          maxLength={200}
          value={m.nombre}
          onChange={(e) => cambiar({ nombre: e.target.value })}
        />
      </Campo>

      <label className="casilla">
        <input
          type="checkbox"
          checked={m.electiva}
          onChange={(e) => cambiar({ electiva: e.target.checked })}
        />
        Electiva
      </label>
      {m.electiva && (
        <Campo id="materia-grupo" etiqueta="Grupo electivo" opcional>
          <input
            id="materia-grupo"
            maxLength={100}
            value={m.grupoElectivo ?? ''}
            onChange={(e) => cambiar({ grupoElectivo: e.target.value })}
          />
        </Campo>
      )}

      <Campo
        id="materia-previo"
        etiqueta="Prerrequisitos"
        ayuda="Materias que deben estar aprobadas para cursar esta, según la fuente."
      >
        {elegidas.length > 0 && (
          <ul className="malla-chips" aria-label="Prerrequisitos elegidos">
            {elegidas.map((o) => (
              <li key={o.clave} className="malla-chip">
                {o.sigla.trim() ? `${siglaDe(o)} · ${nombreDe(o)}` : nombreDe(o)}
                <button
                  type="button"
                  aria-label={`Quitar ${o.sigla.trim() || nombreDe(o)} de los prerrequisitos`}
                  onClick={() =>
                    cambiar({ prerrequisitos: m.prerrequisitos.filter((p) => p.clave !== o.clave) })
                  }
                >
                  ×
                </button>
              </li>
            ))}
          </ul>
        )}
        <select
          id="materia-previo"
          value=""
          aria-describedby="materia-previo-ayuda"
          disabled={grupos.length === 0}
          onChange={(e) =>
            cambiar({
              prerrequisitos: [...m.prerrequisitos, { clave: e.target.value, nota: null }],
            })
          }
        >
          <option value="">Agregar prerrequisito…</option>
          {grupos.map((g) => (
            <optgroup key={g.clave} label={g.titulo}>
              {g.items.map((o) => (
                <option key={o.clave} value={o.clave}>
                  {siglaDe(o)} · {nombreDe(o)}
                </option>
              ))}
            </optgroup>
          ))}
        </select>
      </Campo>

      {(['area', 'mencion'] as const).map((campo) => (
        <Campo
          key={campo}
          id={`materia-${campo}`}
          etiqueta={campo === 'area' ? 'Área' : 'Mención'}
          opcional
          ayuda="Como la nombra el plan."
        >
          <input
            id={`materia-${campo}`}
            maxLength={100}
            list={`materia-${campo}-usadas`}
            value={m[campo] ?? ''}
            onChange={(e) => cambiar({ [campo]: e.target.value })}
          />
          <datalist id={`materia-${campo}-usadas`}>
            {valoresDe(materias, campo).map((v) => (
              <option key={v} value={v} />
            ))}
          </datalist>
        </Campo>
      ))}
    </CajonFormulario>
  );
}
