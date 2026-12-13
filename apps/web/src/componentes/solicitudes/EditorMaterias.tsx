import { Campo } from '../comunes.tsx';
import { materiasLlenas, type MateriaEscrita } from './textos.ts';

interface Props {
  prefijo: string;
  materias: MateriaEscrita[];
  onCambiar: (materias: MateriaEscrita[]) => void;
  /** Límite provisional; superarlo solo avisa. */
  limite?: number;
}

/** Materias pedidas en un caso especial. */
export default function EditorMaterias({ prefijo, materias, onCambiar, limite }: Readonly<Props>) {
  const cambiar = (i: number, cambio: Partial<MateriaEscrita>) =>
    onCambiar(materias.map((m, j) => (j === i ? { ...m, ...cambio } : m)));
  const cantidad = materiasLlenas(materias).length;
  return (
    <fieldset className="campo campo--grupo campo--completo">
      <legend>Materias pedidas</legend>
      {materias.map((m, i) => (
        <div className="fila-materia" key={i}>
          <Campo id={`${prefijo}-materia-${i}`} etiqueta={`Materia ${i + 1}`}>
            <input
              id={`${prefijo}-materia-${i}`}
              maxLength={100}
              value={m.materia}
              onChange={(e) => cambiar(i, { materia: e.target.value })}
            />
          </Campo>
          <Campo id={`${prefijo}-grupo-${i}`} etiqueta={`Grupo ${i + 1}`}>
            <input
              id={`${prefijo}-grupo-${i}`}
              maxLength={20}
              value={m.grupo}
              onChange={(e) => cambiar(i, { grupo: e.target.value })}
            />
          </Campo>
          {materias.length > 1 && (
            <button
              type="button"
              className="boton boton--secundario boton--pequeno"
              aria-label={`Quitar materia ${i + 1}`}
              onClick={() => onCambiar(materias.filter((_, j) => j !== i))}
            >
              Quitar
            </button>
          )}
        </div>
      ))}
      <button
        type="button"
        className="boton boton--secundario boton--pequeno fila-materia__agregar"
        disabled={materias.length >= 30}
        onClick={() => onCambiar([...materias, { materia: '', grupo: '' }])}
      >
        Agregar materia
      </button>
      {limite !== undefined && cantidad > limite && (
        <p role="status" className="mensaje mensaje--aviso">
          Son {cantidad} materias y el límite provisional es {limite}. Se registrará igualmente, con
          este aviso.
        </p>
      )}
    </fieldset>
  );
}
