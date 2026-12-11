import { useState } from 'react';
import { Paginacion } from '../Paginacion.tsx';
import { franjasDe, type Franja } from './franjas.ts';
import { DIAS } from './horario.ts';
import { enSemestre, mismaSigla, type GrupoVista } from './modelo.ts';
import { usePaginaLocal } from './usePaginaLocal.ts';
import VistaSemanal from './VistaSemanal.tsx';

interface Props {
  grupos: GrupoVista[];
  semestre: string;
  conAdvertencia: ReadonlySet<string>;
  onAbrir: (franja: Franja) => void;
}

type Modo = 'semana' | 'dia' | 'lista';

const MODOS: { id: Modo; titulo: string }[] = [
  { id: 'semana', titulo: 'Semana' },
  { id: 'dia', titulo: 'Día' },
  { id: 'lista', titulo: 'Lista' },
];

/** Horario de la oferta, separado de la edición: por semestre, materia, grupo o docente. */
export default function HorarioOferta({
  grupos,
  semestre,
  conAdvertencia,
  onAbrir,
}: Readonly<Props>) {
  // En pantallas angostas, seis columnas no son legibles: se empieza por un día.
  const [modo, setModo] = useState<Modo>(() => (window.innerWidth < 800 ? 'dia' : 'semana'));
  const [dia, setDia] = useState(1);
  const [materia, setMateria] = useState('');
  const [grupo, setGrupo] = useState('');
  const [docente, setDocente] = useState('');

  // Las opciones salen del semestre elegido; un filtro que dejó de existir se ignora.
  const delSemestre = grupos.filter((g) => enSemestre(g, semestre));
  const materias = [
    ...new Map(delSemestre.map((g) => [g.materiaSigla.toUpperCase(), g])).values(),
  ].sort((a, b) => a.materiaSigla.localeCompare(b.materiaSigla));
  const materiaVigente = materias.some((m) => mismaSigla(m.materiaSigla, materia)) ? materia : '';
  const gruposDeMateria = delSemestre
    .filter((g) => materiaVigente && mismaSigla(g.materiaSigla, materiaVigente))
    .sort((a, b) => a.codigo.localeCompare(b.codigo));
  const grupoVigente = gruposDeMateria.some((g) => g.clave === grupo) ? grupo : '';
  const docentes = [
    ...new Map(
      delSemestre.flatMap((g) => (g.docente ? [[g.docente.id, g.docente] as const] : [])),
    ).values(),
  ].sort((a, b) => a.nombreCompleto.localeCompare(b.nombreCompleto));
  const docenteVigente = docentes.some((d) => String(d.id) === docente) ? docente : '';

  const visibles = delSemestre.filter(
    (g) =>
      (!materiaVigente || mismaSigla(g.materiaSigla, materiaVigente)) &&
      (!grupoVigente || g.clave === grupoVigente) &&
      (!docenteVigente || String(g.docente?.id ?? '') === docenteVigente),
  );
  // Con un solo semestre a la vista, el color distingue materias; si no, semestres.
  const siglas = materias.map((m) => m.materiaSigla.toUpperCase());
  const colorDe = (g: GrupoVista) =>
    (semestre === '' ? (g.semestre ?? 0) : siglas.indexOf(g.materiaSigla.toUpperCase()) + 1) % 10;

  const conDomingo = visibles.some((g) => g.sesiones.some((s) => s.dia === 7));
  const dias = modo === 'dia' ? [dia] : conDomingo ? [1, 2, 3, 4, 5, 6, 7] : [1, 2, 3, 4, 5, 6];
  const sinHorario = visibles.filter((g) => g.sesiones.length === 0).length;

  return (
    <div className="tarjeta horario">
      <div className="horario__controles" role="group" aria-label="Filtrar el horario">
        <div className="campo">
          <label htmlFor="horario-materia">Materia</label>
          <select
            id="horario-materia"
            value={materiaVigente}
            onChange={(e) => {
              setMateria(e.target.value);
              setGrupo('');
            }}
          >
            <option value="">Todas</option>
            {materias.map((m) => (
              <option key={m.materiaSigla} value={m.materiaSigla}>
                {m.materiaSigla} · {m.materiaNombre}
              </option>
            ))}
          </select>
        </div>
        <div className="campo horario__corto">
          <label htmlFor="horario-grupo">Grupo</label>
          <select
            id="horario-grupo"
            value={grupoVigente}
            disabled={!materiaVigente}
            onChange={(e) => setGrupo(e.target.value)}
          >
            <option value="">Todos</option>
            {gruposDeMateria.map((g) => (
              <option key={g.clave} value={g.clave}>
                {g.codigo}
              </option>
            ))}
          </select>
        </div>
        <div className="campo">
          <label htmlFor="horario-docente">Docente</label>
          <select
            id="horario-docente"
            value={docenteVigente}
            onChange={(e) => setDocente(e.target.value)}
          >
            <option value="">Todos</option>
            {docentes.map((d) => (
              <option key={d.id} value={d.id}>
                {d.nombreCompleto}
              </option>
            ))}
          </select>
        </div>
        {modo === 'dia' && (
          <div className="campo horario__corto">
            <label htmlFor="horario-dia">Día</label>
            <select id="horario-dia" value={dia} onChange={(e) => setDia(Number(e.target.value))}>
              {DIAS.map((d, i) => (
                <option key={d} value={i + 1}>
                  {d}
                </option>
              ))}
            </select>
          </div>
        )}
        <div className="selector" role="group" aria-label="Vista del horario">
          {MODOS.map((m) => (
            <button
              key={m.id}
              type="button"
              className="selector__opcion"
              aria-pressed={modo === m.id}
              onClick={() => setModo(m.id)}
            >
              {m.titulo}
            </button>
          ))}
        </div>
      </div>
      <p className="nota nota--pequena" aria-live="polite">
        {visibles.length} {visibles.length === 1 ? 'grupo' : 'grupos'}
        {sinHorario > 0 && ` (${sinHorario} sin horario)`}.
        {modo !== 'lista' &&
          ' Pulse un bloque para ver su detalle; el borde rojo señala una advertencia.'}
      </p>
      {modo === 'lista' ? (
        <ListaSesiones
          grupos={visibles}
          clave={[semestre, materiaVigente, grupoVigente, docenteVigente].join('|')}
        />
      ) : (
        <VistaSemanal
          grupos={visibles}
          dias={dias}
          conAdvertencia={conAdvertencia}
          colorDe={colorDe}
          onAbrir={onAbrir}
        />
      )}
    </div>
  );
}

function ListaSesiones({ grupos, clave }: Readonly<{ grupos: GrupoVista[]; clave: string }>) {
  const filas = franjasDe(grupos).flatMap((f) => f.grupos.map((g) => ({ f, g })));
  const { resultado, irA } = usePaginaLocal(filas, 15, clave);
  return (
    <>
      <section className="tabla-desplazable" aria-label="Lista de sesiones" tabIndex={0}>
        <table className="tabla-compacta">
          <thead>
            <tr>
              <th scope="col">Día</th>
              <th scope="col">Horario</th>
              <th scope="col">Materia y grupo</th>
              <th scope="col">Docente</th>
            </tr>
          </thead>
          <tbody>
            {filas.length === 0 && (
              <tr>
                <td colSpan={4} className="tabla__vacia">
                  No hay sesiones para mostrar con estos filtros.
                </td>
              </tr>
            )}
            {resultado.elementos.map(({ f, g }) => (
              <tr key={`${g.clave}-${f.dia}-${f.horaInicio}-${f.horaFin}`}>
                <td>{DIAS[f.dia - 1]}</td>
                <td>
                  {f.horaInicio}–{f.horaFin}
                </td>
                <td>
                  <strong>
                    {g.materiaSigla} · {g.codigo}
                  </strong>{' '}
                  {g.materiaNombre}
                </td>
                <td>{g.docente?.nombreCompleto ?? 'Sin docente'}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>
      <Paginacion resultado={resultado} onCambiar={irA} />
    </>
  );
}
