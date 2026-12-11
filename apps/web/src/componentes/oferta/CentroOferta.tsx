import { useMemo, useState, type ReactNode } from 'react';
import type { Modalidad } from '../../api/oferta.ts';
import Cajon from '../Cajon.tsx';
import { Indicador } from '../comunes.tsx';
import Icono from '../Icono.tsx';
import Pestanas, { type Pestana } from '../Pestanas.tsx';
import EditorGrupo from './EditorGrupo.tsx';
import ExploradorMaterias from './ExploradorMaterias.tsx';
import type { Franja } from './franjas.ts';
import { nombreDia, type AvisoHorario } from './horario.ts';
import HorarioOferta from './HorarioOferta.tsx';
import {
  claveSemestre,
  esCruce,
  huella,
  mismaSigla,
  ordenarSemestres,
  type Edicion,
  type GrupoEditable,
  type GrupoVista,
  type MateriaVista,
} from './modelo.ts';
import PanelAdvertencias from './PanelAdvertencias.tsx';
import PanelMateria, { FichaGrupo } from './PanelMateria.tsx';

interface Props {
  materias: MateriaVista[];
  grupos: GrupoVista[];
  avisos: AvisoHorario[];
  /** Semestre con el que se empieza; vacío muestra todos. */
  semestreInicial?: string;
  /** Solo al registrar; sin esto es una consulta. */
  edicion?: Edicion;
  modalidades?: Modalidad[];
  conReferencia?: boolean;
  /** Pestañas propias del registro o de la consulta. */
  extra?: (Pestana & { contenido: (abrirGrupo: (clave: string) => void) => ReactNode })[];
}

type Panel =
  | { tipo: 'materia'; sigla: string; destacado?: string }
  | { tipo: 'grupo'; original: GrupoEditable; borrador: GrupoEditable; desdeMateria: boolean }
  | { tipo: 'franja'; franja: Franja };

const nombreSemestre = (s: string) => {
  if (s === '') return 'Todos los semestres';
  return s === 'E' ? 'Electivas sin semestre' : `Semestre ${s}`;
};

/**
 * Centro de planificación de una oferta (MOD-06; RF-17, RF-18; CU-17, CU-18): indicadores, materias,
 * horario y advertencias. Sirve al registro y a la consulta; los grupos se abren de a uno.
 */
export default function CentroOferta({
  materias,
  grupos,
  avisos,
  semestreInicial = '',
  edicion,
  modalidades = [],
  conReferencia = false,
  extra = [],
}: Readonly<Props>) {
  const [pestana, setPestana] = useState('materias');
  const [semestre, setSemestre] = useState(semestreInicial);
  const [panel, setPanel] = useState<Panel>();
  // Qué se pidió hacer con una edición sin aplicar: se confirma antes de perderla.
  const [porConfirmar, setPorConfirmar] = useState<'cerrar' | 'volver'>();

  const semestres = ordenarSemestres(materias.map((m) => claveSemestre(m.semestre)));
  const conAdvertencia = useMemo(() => new Set(avisos.flatMap((a) => a.grupos)), [avisos]);
  const docentes = new Set(grupos.flatMap((g) => (g.docente ? [g.docente.id] : []))).size;
  const programadas = new Set(grupos.map((g) => g.materiaSigla.toUpperCase())).size;
  const cruces = avisos.filter(esCruce).length;
  const sinDocente = grupos.filter((g) => !g.docente).length;

  const nombreDe = (sigla: string) =>
    materias.find((m) => mismaSigla(m.sigla, sigla))?.nombre ?? 'no está en la malla elegida';

  function abrirEditor(original: GrupoEditable, desdeMateria: boolean) {
    setPanel({ tipo: 'grupo', original, borrador: original, desdeMateria });
  }

  function abrirGrupo(clave: string) {
    const borrador = edicion?.borrador(clave);
    const g = grupos.find((x) => x.clave === clave);
    if (borrador) abrirEditor(borrador, false);
    else if (g) setPanel({ tipo: 'materia', sigla: g.materiaSigla, destacado: clave });
  }

  function abrirMateria(sigla: string) {
    const vacia = !grupos.some((g) => mismaSigla(g.materiaSigla, sigla));
    const quitados = edicion?.quitados.some((g) => mismaSigla(g.materiaSigla, sigla));
    if (edicion && vacia && !quitados) abrirEditor(edicion.nuevo(sigla), false);
    else setPanel({ tipo: 'materia', sigla });
  }

  function salirDelGrupo(a: 'cerrar' | 'volver') {
    setPorConfirmar(undefined);
    setPanel((p) =>
      a === 'volver' && p?.tipo === 'grupo'
        ? { tipo: 'materia', sigla: p.original.materiaSigla, destacado: p.original.clave }
        : undefined,
    );
  }

  function pedirSalir(a: 'cerrar' | 'volver') {
    const sucio = panel?.tipo === 'grupo' && huella(panel.borrador) !== huella(panel.original);
    if (sucio) setPorConfirmar(a);
    else salirDelGrupo(a);
  }

  let tonoAvisos: 'bien' | 'aviso' | 'critico' = 'bien';
  if (cruces > 0) tonoAvisos = 'critico';
  else if (avisos.length > 0) tonoAvisos = 'aviso';

  const pestanas: Pestana[] = [
    { id: 'materias', titulo: 'Materias y grupos', icono: 'materia' },
    { id: 'horario', titulo: 'Horario', icono: 'horario' },
    {
      id: 'advertencias',
      titulo: 'Advertencias',
      icono: 'alerta',
      cantidad: avisos.length,
      alerta: avisos.length > 0,
    },
    ...extra,
  ];
  const propia = extra.find((x) => x.id === pestana);
  const filtraSemestre = pestana === 'materias' || pestana === 'horario';

  return (
    <div className="centro-oferta">
      <ul className="indicadores" aria-label="Resumen de la oferta">
        <Indicador
          icono="materia"
          valor={programadas}
          titulo="Materias programadas"
          detalle={edicion && `de ${materias.filter((m) => m.enMalla).length} en la malla`}
        />
        <Indicador icono="grupo" valor={grupos.length} titulo="Grupos" />
        <Indicador
          icono="docente"
          valor={docentes}
          titulo="Docentes asignados"
          detalle={
            sinDocente > 0
              ? `${sinDocente} ${sinDocente === 1 ? 'grupo' : 'grupos'} sin docente`
              : undefined
          }
        />
        <Indicador
          icono="alerta"
          valor={avisos.length}
          titulo="Advertencias"
          detalle={
            cruces > 0 ? `${cruces} ${cruces === 1 ? 'cruce' : 'cruces'} de horario` : undefined
          }
          tono={tonoAvisos}
        />
      </ul>

      <Pestanas
        etiqueta="Secciones de la oferta"
        pestanas={pestanas}
        activa={pestana}
        onCambiar={setPestana}
      >
        {filtraSemestre && semestres.length > 0 && (
          <div className="semestres" role="group" aria-label="Semestre">
            <span aria-hidden="true">Semestre</span>
            <div className="selector">
              {['', ...semestres].map((s) => (
                <button
                  key={s}
                  type="button"
                  className="selector__opcion"
                  aria-pressed={semestre === s}
                  aria-label={nombreSemestre(s)}
                  onClick={() => setSemestre(s)}
                >
                  {s === '' ? 'Todos' : s === 'E' ? 'Electivas' : s}
                </button>
              ))}
            </div>
          </div>
        )}
        {pestana === 'materias' && (
          <ExploradorMaterias
            materias={materias}
            grupos={grupos}
            avisos={avisos}
            semestre={semestre}
            editable={Boolean(edicion)}
            conReferencia={conReferencia}
            onAbrir={abrirMateria}
          />
        )}
        {pestana === 'horario' && (
          <HorarioOferta
            grupos={grupos}
            semestre={semestre}
            conAdvertencia={conAdvertencia}
            onAbrir={(franja) => setPanel({ tipo: 'franja', franja })}
          />
        )}
        {pestana === 'advertencias' && (
          <PanelAdvertencias
            avisos={avisos}
            grupos={grupos}
            editable={Boolean(edicion)}
            onAbrirGrupo={abrirGrupo}
          />
        )}
        {propia?.contenido(abrirGrupo)}
      </Pestanas>

      {panel?.tipo === 'materia' && (
        <Cajon
          titulo={`${panel.sigla} · ${nombreDe(panel.sigla)}`}
          onCerrar={() => setPanel(undefined)}
        >
          <PanelMateria
            sigla={panel.sigla}
            grupos={grupos}
            avisos={avisos}
            edicion={edicion}
            destacado={panel.destacado}
            onEditar={(clave) => {
              const g = edicion?.borrador(clave);
              if (g) abrirEditor(g, true);
            }}
            onNuevo={() => {
              if (edicion) abrirEditor(edicion.nuevo(panel.sigla), true);
            }}
          />
        </Cajon>
      )}
      {panel?.tipo === 'grupo' && edicion && (
        <Cajon
          titulo={
            edicion.borrador(panel.original.clave)
              ? `Editar grupo ${panel.original.codigo}`
              : 'Agregar grupo'
          }
          subtitulo={`${panel.original.materiaSigla} · ${nombreDe(panel.original.materiaSigla)}`}
          onCerrar={() => pedirSalir('cerrar')}
          onVolver={panel.desdeMateria ? () => pedirSalir('volver') : undefined}
        >
          {porConfirmar && (
            <div className="mensaje mensaje--aviso cajon__confirmar" role="alert">
              <p>Hay cambios sin aplicar en este grupo.</p>
              <button
                type="button"
                className="boton boton--peligro boton--pequeno"
                onClick={() => salirDelGrupo(porConfirmar)}
              >
                Descartar
              </button>
              <button
                type="button"
                className="boton boton--secundario boton--pequeno"
                onClick={() => setPorConfirmar(undefined)}
              >
                Seguir editando
              </button>
            </div>
          )}
          <EditorGrupo
            grupo={panel.borrador}
            modalidades={modalidades}
            edicion={edicion}
            onCambiar={(borrador) => setPanel({ ...panel, borrador })}
            onAplicar={() => {
              edicion.aplicar(panel.borrador);
              salirDelGrupo(panel.desdeMateria ? 'volver' : 'cerrar');
            }}
            onCancelar={() => pedirSalir(panel.desdeMateria ? 'volver' : 'cerrar')}
          />
        </Cajon>
      )}
      {panel?.tipo === 'franja' && (
        <Cajon
          titulo={`${nombreDia(panel.franja.dia)}, ${panel.franja.horaInicio}–${panel.franja.horaFin}`}
          subtitulo={`${panel.franja.grupos.length} ${panel.franja.grupos.length === 1 ? 'grupo' : 'grupos'} en este horario`}
          onCerrar={() => setPanel(undefined)}
        >
          <div className="cajon__cuerpo">
            <ul className="fichas">
              {panel.franja.grupos.map((g) => (
                <FichaGrupo key={g.clave} grupo={g} avisos={avisos} conMateria>
                  {edicion && (
                    <button
                      type="button"
                      className="boton boton--secundario boton--pequeno"
                      onClick={() => abrirGrupo(g.clave)}
                    >
                      <Icono nombre="editar" /> Editar{' '}
                      <span className="solo-lector">
                        {g.materiaSigla} grupo {g.codigo}
                      </span>
                    </button>
                  )}
                </FichaGrupo>
              ))}
            </ul>
          </div>
        </Cajon>
      )}
    </div>
  );
}
