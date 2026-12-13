import { useMemo, useState, type ReactNode } from 'react';
import { TAMANO_PAGINA } from '../../api/paginacion.ts';
import { EstadoVacio, Etiqueta } from '../comunes.tsx';
import Icono from '../Icono.tsx';
import { Paginacion } from '../Paginacion.tsx';
import Pestanas, { type Pestana } from '../Pestanas.tsx';
import TablaDatos, { type Columna } from '../TablaDatos.tsx';
import DiagramaMalla from './DiagramaMalla.tsx';
import { prerrequisitosPorMateria, unirConY } from './disenoMalla.ts';
import { claseArea, nombreDe, siglaDe, valoresDe, type Malla, type Nodo } from './modeloMalla.ts';

/** Operaciones sobre un borrador; una versión registrada no las tiene. */
export interface EdicionMalla {
  ocupado: boolean;
  onAgregar: (semestre: number | null) => void;
  onEditar: (clave: string) => void;
  onEliminar: (clave: string) => void;
  onComprobar: (claves: string[]) => void;
}

interface Props {
  malla: Malla;
  edicion?: EdicionMalla;
  /** Pestañas propias de quien la usa, después de las comunes. */
  adicionales?: (Pestana & { contenido: ReactNode })[];
}

/** Las tres vistas de una malla, versión o borrador: diagrama, materias y prerrequisitos. */
export default function VistaMalla({ malla, edicion, adicionales = [] }: Readonly<Props>) {
  const { materias, relaciones } = malla;
  const [pestana, setPestana] = useState('diagrama');
  const [enfocada, setEnfocada] = useState<string>();
  const [semestre, setSemestre] = useState<Semestre>(1);
  const filas = useMemo(
    () => prerrequisitosPorMateria(materias, relaciones),
    [materias, relaciones],
  );

  const agregar = edicion && (
    <button
      type="button"
      className="boton boton--secundario boton--pequeno malla-agregar"
      onClick={() => edicion.onAgregar(typeof semestre === 'number' ? semestre : null)}
    >
      <Icono nombre="mas" /> Agregar materia
    </button>
  );

  return (
    <Pestanas
      etiqueta="Vistas de la malla"
      pestanas={[
        { id: 'diagrama', titulo: 'Diagrama', icono: 'cambios' },
        { id: 'materias', titulo: 'Materias', icono: 'materia', cantidad: materias.length },
        { id: 'previos', titulo: 'Prerrequisitos', icono: 'documento', cantidad: filas.length },
        ...adicionales,
      ]}
      activa={pestana}
      onCambiar={(p) => {
        setEnfocada(undefined);
        setPestana(p);
      }}
    >
      {pestana === 'diagrama' &&
        (materias.length === 0 && !malla.semestres ? (
          <EstadoVacio
            titulo="La malla todavía no tiene materias."
            icono="materia"
            accion={agregar}
          >
            Agregue la primera materia o indique los semestres en «Datos del plan».
          </EstadoVacio>
        ) : (
          <DiagramaMalla
            malla={malla}
            inicial={enfocada}
            extra={agregar}
            acciones={edicion && ((m) => <AccionesMateria materia={m} edicion={edicion} />)}
          />
        ))}
      {pestana === 'materias' && (
        <TablaMaterias
          malla={malla}
          edicion={edicion}
          agregar={agregar}
          semestre={semestre}
          onSemestre={setSemestre}
          onVer={(clave) => {
            setEnfocada(clave);
            setPestana('diagrama');
          }}
        />
      )}
      {pestana === 'previos' && <TablaPrerrequisitos materias={materias} filas={filas} />}
      {adicionales.find((a) => a.id === pestana)?.contenido}
    </Pestanas>
  );
}

function AccionesMateria({
  materia: m,
  edicion,
}: Readonly<{ materia: Nodo; edicion: EdicionMalla }>) {
  const cual = m.sigla.trim() || nombreDe(m);
  return (
    <>
      {m.porComprobar && (
        <button
          type="button"
          className="boton boton--secundario boton--pequeno"
          disabled={edicion.ocupado}
          onClick={() => edicion.onComprobar([m.clave])}
        >
          Dar por comprobada <span className="solo-lector">{cual}</span>
        </button>
      )}
      <button
        type="button"
        className="boton boton--secundario boton--pequeno"
        onClick={() => edicion.onEditar(m.clave)}
      >
        Editar <span className="solo-lector">{cual}</span>
      </button>
      <button
        type="button"
        className="boton boton--secundario boton--pequeno"
        disabled={edicion.ocupado}
        onClick={() => edicion.onEliminar(m.clave)}
      >
        Eliminar <span className="solo-lector">{cual}</span>
      </button>
    </>
  );
}

/** `null` son las materias sin semestre. */
type Semestre = number | null | 'todos';

/** Un semestre a la vez, en una tabla compacta con las acciones de cada materia. */
function TablaMaterias({
  malla: { materias, relaciones, semestres },
  edicion,
  agregar,
  semestre,
  onSemestre,
  onVer,
}: Readonly<{
  malla: Malla;
  edicion?: EdicionMalla;
  agregar: ReactNode;
  semestre: Semestre;
  onSemestre: (s: Semestre) => void;
  onVer: (clave: string) => void;
}>) {
  const porClave = new Map(materias.map((m) => [m.clave, m]));
  const areas = valoresDe(materias, 'area');
  const ultimo = Math.max(semestres ?? 0, ...materias.map((m) => m.semestre ?? 0));
  const opciones: Semestre[] = [
    ...Array.from({ length: ultimo }, (_, i) => i + 1),
    ...(materias.some((m) => m.semestre === null) ? [null] : []),
    'todos',
  ];
  const actual = opciones.includes(semestre) ? semestre : (opciones[0] as Semestre);
  const del = (s: Semestre) => materias.filter((m) => s === 'todos' || m.semestre === s);
  const filas = del(actual);
  const porComprobar = filas.filter((m) => m.porComprobar);
  const nombre = (s: Semestre) =>
    s === 'todos' ? 'Todas las materias' : s === null ? 'Sin semestre' : `Semestre ${s}`;
  const fuera = semestres !== null && typeof actual === 'number' && actual > semestres;

  const columnas: Columna<Nodo>[] = [
    {
      titulo: 'Materia',
      celda: (m) => (
        <>
          <button type="button" className="enlace celda-principal" onClick={() => onVer(m.clave)}>
            {nombreDe(m)}
            <span className="solo-lector"> (ver en el diagrama)</span>
          </button>
          <span className="celda-secundaria">{siglaDe(m)}</span>
          {m.porComprobar && <Etiqueta tono="aviso">Por comprobar</Etiqueta>}
        </>
      ),
    },
    ...(actual === 'todos'
      ? [{ titulo: 'Semestre', celda: (m: Nodo) => m.semestre ?? 'Sin semestre' }]
      : []),
    {
      titulo: 'Tipo',
      celda: (m) => (
        <>
          <span className="celda-principal">{m.electiva ? 'Electiva' : 'Obligatoria'}</span>
          {m.grupoElectivo && <span className="celda-secundaria">{m.grupoElectivo}</span>}
        </>
      ),
    },
    ...(areas.length > 0 || materias.some((m) => m.mencion)
      ? [
          {
            titulo: 'Área y mención',
            celda: (m: Nodo) =>
              m.area || m.mencion ? (
                <>
                  {m.area && (
                    <span className={`malla-area-nombre${claseArea(areas, m.area)}`}>{m.area}</span>
                  )}
                  {m.mencion && <span className="celda-secundaria">{m.mencion}</span>}
                </>
              ) : (
                '—'
              ),
          },
        ]
      : []),
    {
      titulo: 'Prerrequisitos',
      celda: (m) =>
        [...new Set(relaciones.filter((r) => r.destino === m.clave).map((r) => r.origen))]
          .map((c) => porClave.get(c))
          .filter((p): p is Nodo => p !== undefined)
          .map((p) => p.sigla.trim() || nombreDe(p))
          .join(', ') || '—',
    },
    ...(edicion
      ? [
          {
            titulo: 'Acciones',
            clase: 'tabla__acciones',
            celda: (m: Nodo) => (
              <span className="malla-fila__acciones">
                <AccionesMateria materia={m} edicion={edicion} />
              </span>
            ),
          },
        ]
      : []),
  ];

  return (
    <div className="malla-materias">
      <div className="malla-semestres" role="group" aria-label="Semestre">
        <span aria-hidden="true">Semestre</span>
        <div className="pestanas">
          {opciones.map((s) => {
            const suyas = del(s);
            const pendientes = suyas.some((m) => m.porComprobar);
            return (
              <button
                key={String(s)}
                type="button"
                className="pestanas__boton"
                aria-pressed={s === actual}
                aria-label={`${nombre(s)}: ${suyas.length} ${suyas.length === 1 ? 'materia' : 'materias'}${pendientes ? ', con materias por comprobar' : ''}`}
                onClick={() => onSemestre(s)}
              >
                {s === 'todos' ? 'Todas' : (s ?? 'Sin semestre')}
                {pendientes && <span className="malla-semestres__aviso" aria-hidden="true" />}
              </button>
            );
          })}
        </div>
        {agregar}
      </div>
      {fuera && (
        <p className="mensaje mensaje--aviso">
          Este semestre supera los {semestres} declarados: mueva o elimine sus materias, o cambie la
          cantidad en «Datos del plan».
        </p>
      )}
      {edicion && porComprobar.length > 0 && (
        <div className="mensaje mensaje--aviso malla-comprobar">
          <span>
            {porComprobar.length === 1
              ? 'Hay 1 materia leída de un archivo.'
              : `Hay ${porComprobar.length} materias leídas de un archivo.`}{' '}
            Compárelas con el original y corrija lo que haga falta.
          </span>
          <button
            type="button"
            className="boton boton--secundario boton--pequeno"
            disabled={edicion.ocupado}
            onClick={() => edicion.onComprobar(porComprobar.map((m) => m.clave))}
          >
            Dar todas por comprobadas
          </button>
        </div>
      )}
      <TablaDatos
        titulo={nombre(actual)}
        total={filas.length}
        filas={filas}
        clave={(m) => m.clave}
        vacio={
          <EstadoVacio titulo="No hay materias en este semestre." icono="materia">
            {edicion && 'Use «Agregar materia» para empezar.'}
          </EstadoVacio>
        }
        columnas={columnas}
      />
    </div>
  );
}

/** La información de las flechas, en texto: qué materias exige cada una. */
function TablaPrerrequisitos({
  materias,
  filas,
}: Readonly<{ materias: Nodo[]; filas: ReturnType<typeof prerrequisitosPorMateria> }>) {
  const [pedida, setPedida] = useState(0);
  const porClave = new Map(materias.map((m) => [m.clave, m]));
  const ultima = Math.max(0, Math.ceil(filas.length / TAMANO_PAGINA) - 1);
  const pagina = Math.min(pedida, ultima);
  const nombre = (clave: string) => {
    const m = porClave.get(clave);
    return m ? nombreDe(m) : clave;
  };
  const elementos = filas.slice(pagina * TAMANO_PAGINA, (pagina + 1) * TAMANO_PAGINA);
  return (
    <TablaDatos
      titulo="Materias que son prerrequisito"
      total={filas.length}
      filas={elementos}
      clave={(f) => f.materia}
      vacio="No hay prerrequisitos registrados."
      columnas={[
        {
          titulo: 'Materia',
          celda: (f) => (
            <>
              <span className="celda-principal">{nombre(f.materia)}</span>
              <span className="celda-secundaria">{porClave.get(f.materia)?.sigla}</span>
            </>
          ),
        },
        {
          titulo: 'Es prerrequisito de',
          celda: (f) => unirConY(f.requeridaPor.map(nombre)),
        },
      ]}
      pie={
        <Paginacion
          resultado={{ elementos, pagina, tamano: TAMANO_PAGINA, total: filas.length }}
          onCambiar={setPedida}
        />
      }
    />
  );
}
