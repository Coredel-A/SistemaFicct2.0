import { useEffect, useMemo, useState, type FormEvent } from 'react';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  obtenerAlcanceMalla,
  obtenerConfiguracionDocumento,
  registrarMalla,
  type AlcanceMalla,
  type ConfiguracionDocumentoMalla,
  type DetalleMalla,
  type MateriaMalla,
  type RelacionMalla,
} from '../../api/malla.ts';
import EncabezadoPagina, { type Miga } from '../EncabezadoPagina.tsx';
import MensajeError from '../MensajeError.tsx';
import { useAvisoCambios } from '../navegacion.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';
import VistaMalla from './VistaMalla.tsx';

/** Límites técnicos de captura; coinciden con la API. No son reglas académicas. */
const MAX_ANIOS = 15;
const MAX_SEMESTRES = 20;

interface FilaMateria {
  /** Identificador interno de la fila: los prerrequisitos siguen a la materia si cambia su sigla. */
  clave: string;
  sigla: string;
  nombre: string;
  /** Nulo solo en electivas que la fuente no ubica en un semestre. */
  semestre: number | null;
  electiva: boolean;
  grupoElectivo: string;
  /** Claves de las materias que figuran como prerrequisito de esta. */
  prerrequisitos: string[];
}

interface Props {
  /** Versión tomada como base: sus datos se copian para revisarlos; no se modifica. */
  base?: DetalleMalla;
  onRegistrada: (detalle: DetalleMalla) => void;
  onCancelar: () => void;
  migas?: Miga[];
  onSesionTerminada: (error: ErrorApi) => void;
}

let contador = 0;
const nuevaClave = () => `m${++contador}`;

function filasDesde(base: DetalleMalla): FilaMateria[] {
  const claves = new Map(base.materias.map((m) => [m.sigla, nuevaClave()]));
  return base.materias.map((m) => ({
    clave: claves.get(m.sigla) as string,
    sigla: m.sigla,
    nombre: m.nombre,
    semestre: m.semestre,
    electiva: m.electiva,
    grupoElectivo: m.grupoElectivo ?? '',
    prerrequisitos: base.relaciones
      .filter((r) => r.destino === m.sigla && claves.has(r.origen))
      .map((r) => claves.get(r.origen) as string),
  }));
}

const tamanoMiB = (bytes: number) => {
  const mib = bytes / (1024 * 1024);
  return Number.isInteger(mib) ? String(mib) : mib.toFixed(2);
};

/**
 * Registro de una versión completa de la malla (CU-18) con su documento fuente. Las materias se
 * ubican por semestre y cada una indica sus prerrequisitos según la fuente; la vista previa muestra
 * la malla mientras se completa. Siempre crea una versión nueva: la versión base, si existe, solo se
 * copia como punto de partida y queda referenciada.
 */
export default function FormularioMalla({
  base,
  onRegistrada,
  onCancelar,
  migas,
  onSesionTerminada,
}: Readonly<Props>) {
  const v = base?.version;
  const semestresBase =
    v?.cantidadSemestres ??
    (base ? Math.max(0, ...base.materias.map((m) => m.semestre ?? 0)) || '' : '');
  const [carreraCodigo, setCarreraCodigo] = useState(v?.carreraCodigo ?? '');
  const [carreraNombre, setCarreraNombre] = useState(v?.carreraNombre ?? '');
  const [planCodigo, setPlanCodigo] = useState(v?.planCodigo ?? '');
  const [vigenteDesde, setVigenteDesde] = useState('');
  const [documento, setDocumento] = useState<File | null>(null);
  const [duracionAnios, setDuracionAnios] = useState(String(v?.duracionAnios ?? ''));
  const [cantidadSemestres, setCantidadSemestres] = useState(String(semestresBase));
  const [materias, setMaterias] = useState<FilaMateria[]>(() => (base ? filasDesde(base) : []));
  const [configuracion, setConfiguracion] = useState<ConfiguracionDocumentoMalla>();
  const [alcance, setAlcance] = useState<AlcanceMalla>();
  const [guardando, setGuardando] = useState(false);
  const { error, manejar, setError } = useManejoErrores(onSesionTerminada);
  const [inicial] = useState(() =>
    JSON.stringify([
      carreraCodigo,
      carreraNombre,
      planCodigo,
      duracionAnios,
      cantidadSemestres,
      materias,
    ]),
  );
  const { aviso, liberar } = useAvisoCambios(
    vigenteDesde !== '' ||
      documento !== null ||
      JSON.stringify([
        carreraCodigo,
        carreraNombre,
        planCodigo,
        duracionAnios,
        cantidadSemestres,
        materias,
      ]) !== inicial,
  );

  // Las notas de la versión base no se editan aquí, pero se conservan si la relación sigue igual.
  const notasBase = useMemo(
    () => new Map(base?.relaciones.map((r) => [`${r.origen}>${r.destino}`, r.nota]) ?? []),
    [base],
  );

  useEffect(() => {
    let vigente = true;
    Promise.all([obtenerConfiguracionDocumento(), obtenerAlcanceMalla()])
      .then(([c, a]) => {
        if (!vigente) return;
        setConfiguracion(c);
        setAlcance(a);
      })
      .catch((e: unknown) => {
        if (vigente) manejar(e);
      });
    return () => {
      vigente = false;
    };
  }, [manejar]);

  // Con el alcance restringido, la carrera es fija y el plan se elige entre los admitidos.
  const restringido = alcance?.restringido === true;
  const codigoEfectivo = restringido ? (alcance.carreraCodigo ?? '') : carreraCodigo;
  const nombreEfectivo = restringido ? (alcance.carreraNombre ?? '') : carreraNombre;
  const planEfectivo = restringido && !alcance.planes.includes(planCodigo) ? '' : planCodigo;
  const nSemestres = Math.min(MAX_SEMESTRES, Math.max(0, Number(cantidadSemestres) || 0));
  const maxUsado = Math.max(0, ...materias.map((m) => m.semestre ?? 0));
  const semestresVisibles = Array.from({ length: Math.max(nSemestres, maxUsado) }, (_, i) => i + 1);
  const fueraDeRango = materias.filter((m) => m.semestre !== null && m.semestre > nSemestres);
  const porClave = new Map(materias.map((m) => [m.clave, m]));
  const sigla = (clave: string) => porClave.get(clave)?.sigla.trim() ?? '';

  // Vista previa: materias con sigla (la primera aparición de cada sigla) y sus prerrequisitos.
  const previa = useMemo(() => {
    const vistas = new Set<string>();
    const lista: MateriaMalla[] = [];
    materias.forEach((m, i) => {
      const s = m.sigla.trim();
      if (!s || vistas.has(s.toUpperCase())) return;
      vistas.add(s.toUpperCase());
      lista.push({
        id: i + 1,
        sigla: s,
        nombre: m.nombre.trim() || 'Sin nombre',
        semestre: m.semestre,
        electiva: m.electiva,
        grupoElectivo: m.electiva ? m.grupoElectivo.trim() || null : null,
      });
    });
    const siglaDe = new Map(materias.map((m) => [m.clave, m.sigla.trim()]));
    const relaciones: RelacionMalla[] = [];
    for (const m of materias) {
      for (const p of m.prerrequisitos) {
        const origen = siglaDe.get(p);
        if (origen && m.sigla.trim()) {
          relaciones.push({
            id: relaciones.length + 1,
            tipo: 'PRERREQUISITO',
            origen,
            destino: m.sigla.trim(),
            nota: null,
          });
        }
      }
    }
    return { materias: lista, relaciones };
  }, [materias]);

  function cambiar(clave: string, cambio: Partial<FilaMateria>) {
    setMaterias((lista) => lista.map((m) => (m.clave === clave ? { ...m, ...cambio } : m)));
  }

  function agregar(semestre: number | null) {
    setMaterias((lista) => [
      ...lista,
      {
        clave: nuevaClave(),
        sigla: '',
        nombre: '',
        semestre,
        electiva: semestre === null,
        grupoElectivo: '',
        prerrequisitos: [],
      },
    ]);
  }

  function quitar(clave: string) {
    setMaterias((lista) =>
      lista
        .filter((m) => m.clave !== clave)
        .map((m) => ({ ...m, prerrequisitos: m.prerrequisitos.filter((p) => p !== clave) })),
    );
  }

  async function enviar(e: FormEvent) {
    e.preventDefault();
    setError(undefined);
    const problemas: string[] = [];
    if (!documento) problemas.push('Adjunte el documento fuente.');
    if (nSemestres === 0) problemas.push('Indique la cantidad de semestres.');
    if (fueraDeRango.length > 0) {
      problemas.push(
        `Hay materias en semestres mayores que ${nSemestres}: ${fueraDeRango.map((m) => m.sigla || 'sin sigla').join(', ')}.`,
      );
    }
    const completas = materias.filter((m) => m.sigla.trim() || m.nombre.trim());
    if (completas.length === 0) problemas.push('Agregue al menos una materia.');
    if (problemas.length > 0 || !documento) {
      setError({ mensaje: 'Revise los datos antes de registrar.', detalles: problemas });
      return;
    }
    setGuardando(true);
    try {
      const relaciones = completas.flatMap((m) =>
        m.prerrequisitos
          .map(sigla)
          .filter(Boolean)
          .map((origen) => ({
            origen,
            destino: m.sigla.trim(),
            nota: notasBase.get(`${origen}>${m.sigla.trim()}`) ?? null,
          })),
      );
      const detalle = await registrarMalla(
        {
          carreraCodigo: codigoEfectivo.trim(),
          carreraNombre: nombreEfectivo.trim(),
          planCodigo: planEfectivo.trim() || null,
          vigenteDesde: vigenteDesde || null,
          duracionAnios: Number(duracionAnios),
          cantidadSemestres: nSemestres,
          basadaEnId: base?.version.id ?? null,
          materias: completas.map((m) => ({
            sigla: m.sigla.trim(),
            nombre: m.nombre.trim(),
            semestre: m.semestre,
            electiva: m.electiva,
            grupoElectivo: m.electiva ? m.grupoElectivo.trim() || null : null,
          })),
          relaciones,
        },
        documento,
      );
      liberar();
      onRegistrada(detalle);
    } catch (err) {
      manejar(err);
    } finally {
      setGuardando(false);
    }
  }

  const cargaDeshabilitada = configuracion?.cargaHabilitada === false;

  function editorMateria(m: FilaMateria, posicion: number, contexto: string) {
    const etiqueta = m.sigla.trim() || `materia ${posicion} de ${contexto}`;
    const candidatas = materias.filter(
      (o) => o.clave !== m.clave && o.sigla.trim() && !m.prerrequisitos.includes(o.clave),
    );
    const grupos = [
      ...semestresVisibles.map((s) => ({
        titulo: `Semestre ${s}`,
        items: candidatas.filter((o) => o.semestre === s),
      })),
      { titulo: 'Electivas sin semestre', items: candidatas.filter((o) => o.semestre === null) },
    ].filter((g) => g.items.length > 0);
    const id = `malla-${m.clave}`;
    return (
      <li key={m.clave} className="malla-editor__materia">
        <div className="malla-editor__fila">
          <div className="campo">
            <label htmlFor={`${id}-sigla`}>Sigla</label>
            <input
              id={`${id}-sigla`}
              maxLength={20}
              required
              value={m.sigla}
              onChange={(e) => cambiar(m.clave, { sigla: e.target.value })}
            />
          </div>
          <div className="campo malla-editor__nombre">
            <label htmlFor={`${id}-nombre`}>Nombre</label>
            <input
              id={`${id}-nombre`}
              maxLength={200}
              required
              value={m.nombre}
              onChange={(e) => cambiar(m.clave, { nombre: e.target.value })}
            />
          </div>
          <div className="campo">
            <label htmlFor={`${id}-semestre`}>Semestre</label>
            <select
              id={`${id}-semestre`}
              value={m.semestre ?? ''}
              onChange={(e) =>
                cambiar(m.clave, {
                  semestre: e.target.value === '' ? null : Number(e.target.value),
                  electiva: e.target.value === '' ? true : m.electiva,
                })
              }
            >
              {semestresVisibles.map((s) => (
                <option key={s} value={s}>
                  {s}
                </option>
              ))}
              {m.electiva && <option value="">Sin semestre</option>}
            </select>
          </div>
        </div>
        <div className="malla-editor__fila">
          <label className="casilla">
            <input
              type="checkbox"
              checked={m.electiva}
              disabled={m.semestre === null}
              onChange={(e) =>
                cambiar(m.clave, {
                  electiva: e.target.checked,
                  grupoElectivo: e.target.checked ? m.grupoElectivo : '',
                })
              }
            />
            Electiva <span className="solo-lector">({etiqueta})</span>
          </label>
          {m.electiva && (
            <div className="campo">
              <label htmlFor={`${id}-grupo`}>Grupo electivo (opcional)</label>
              <input
                id={`${id}-grupo`}
                maxLength={100}
                value={m.grupoElectivo}
                onChange={(e) => cambiar(m.clave, { grupoElectivo: e.target.value })}
              />
            </div>
          )}
          <button
            type="button"
            className="boton boton--secundario boton--pequeno malla-editor__quitar"
            onClick={() => quitar(m.clave)}
          >
            Quitar <span className="solo-lector">{etiqueta}</span>
          </button>
        </div>
        <div className="malla-editor__prerrequisitos">
          <span className="malla-editor__rotulo">Prerrequisitos</span>
          {m.prerrequisitos.length === 0 && <span className="nota nota--pequena">Ninguno</span>}
          <ul className="malla-chips" aria-label={`Prerrequisitos de ${etiqueta}`}>
            {m.prerrequisitos.map((p) => (
              <li key={p} className="malla-chip">
                {sigla(p) || 'Sin sigla'}
                <button
                  type="button"
                  aria-label={`Quitar prerrequisito ${sigla(p) || 'sin sigla'} de ${etiqueta}`}
                  onClick={() =>
                    cambiar(m.clave, {
                      prerrequisitos: m.prerrequisitos.filter((x) => x !== p),
                    })
                  }
                >
                  ×
                </button>
              </li>
            ))}
          </ul>
          <select
            aria-label={`Agregar prerrequisito a ${etiqueta}`}
            value=""
            disabled={grupos.length === 0}
            onChange={(e) => {
              if (e.target.value) {
                cambiar(m.clave, { prerrequisitos: [...m.prerrequisitos, e.target.value] });
              }
            }}
          >
            <option value="">Agregar prerrequisito…</option>
            {grupos.map((g) => (
              <optgroup key={g.titulo} label={g.titulo}>
                {g.items.map((o) => (
                  <option key={o.clave} value={o.clave}>
                    {o.sigla.trim()} · {o.nombre.trim() || 'sin nombre'}
                  </option>
                ))}
              </optgroup>
            ))}
          </select>
        </div>
      </li>
    );
  }

  const electivasSinSemestre = materias.filter((m) => m.semestre === null);

  return (
    <div className="seccion">
      {aviso}
      <EncabezadoPagina
        titulo="Registrar versión de malla"
        migas={migas}
        descripcion={
          base
            ? `Se registrará una versión nueva a partir de la versión ${base.version.numero}; esa versión no se modifica. Revise los datos y adjunte el documento fuente de los cambios.`
            : 'La versión se registra completa y no se modifica después: un cambio o una corrección se registra como versión nueva.'
        }
      />
      <form className="malla-registro" onSubmit={enviar} aria-label="Nueva versión de malla">
        <div className="tarjeta formulario formulario--ancho">
          <h3 className="subtitulo">1. Carrera y documento fuente</h3>
          <div className="rejilla-campos">
            <div className="campo">
              <label htmlFor="malla-carrera-codigo">Código de carrera</label>
              <input
                id="malla-carrera-codigo"
                required
                maxLength={20}
                readOnly={restringido}
                value={codigoEfectivo}
                onChange={(e) => setCarreraCodigo(e.target.value)}
              />
            </div>
            <div className="campo">
              <label htmlFor="malla-carrera-nombre">Nombre de la carrera</label>
              <input
                id="malla-carrera-nombre"
                required
                maxLength={200}
                readOnly={restringido}
                value={nombreEfectivo}
                onChange={(e) => setCarreraNombre(e.target.value)}
              />
            </div>
            <div className="campo">
              <label htmlFor="malla-plan">
                {restringido ? 'Plan' : 'Código del plan (opcional)'}
              </label>
              {restringido ? (
                <select
                  id="malla-plan"
                  required
                  value={planEfectivo}
                  onChange={(e) => setPlanCodigo(e.target.value)}
                >
                  <option value="">Elija el plan</option>
                  {alcance.planes.map((x) => (
                    <option key={x} value={x}>
                      {x}
                    </option>
                  ))}
                </select>
              ) : (
                <input
                  id="malla-plan"
                  maxLength={40}
                  value={planCodigo}
                  onChange={(e) => setPlanCodigo(e.target.value)}
                />
              )}
            </div>
            <div className="campo">
              <label htmlFor="malla-vigencia">Vigente desde, según la fuente (opcional)</label>
              <input
                id="malla-vigencia"
                type="date"
                value={vigenteDesde}
                onChange={(e) => setVigenteDesde(e.target.value)}
              />
            </div>
            <div className="campo campo--completo">
              <label htmlFor="malla-documento">Documento fuente</label>
              <input
                id="malla-documento"
                type="file"
                aria-required="true"
                disabled={cargaDeshabilitada}
                accept={configuracion?.extensiones.map((x) => `.${x}`).join(',')}
                onChange={(e) => setDocumento(e.target.files?.[0] ?? null)}
              />
              <p className="campo__ayuda">
                Resolución u otro documento del que proviene esta versión
                {configuracion
                  ? ` (${configuracion.extensiones.join(', ').toUpperCase()}; máximo ${tamanoMiB(configuracion.tamanoMaximoBytes)} MiB)`
                  : ''}
                . El registro no acredita que sea la malla oficial vigente.
              </p>
              {cargaDeshabilitada && (
                <p className="mensaje mensaje--aviso" role="status">
                  La carga de documentos está deshabilitada hasta aprobar la retención y los
                  respaldos; por eso no se pueden registrar versiones nuevas.
                </p>
              )}
            </div>
          </div>
        </div>

        <div className="tarjeta formulario formulario--ancho">
          <h3 className="subtitulo">2. Duración del plan</h3>
          <div className="rejilla-campos">
            <div className="campo">
              <label htmlFor="malla-anios">Duración de la carrera (años)</label>
              <input
                id="malla-anios"
                type="number"
                required
                min={1}
                max={MAX_ANIOS}
                value={duracionAnios}
                onChange={(e) => setDuracionAnios(e.target.value)}
              />
            </div>
            <div className="campo">
              <label htmlFor="malla-semestres">Cantidad de semestres</label>
              <input
                id="malla-semestres"
                type="number"
                required
                min={1}
                max={MAX_SEMESTRES}
                value={cantidadSemestres}
                onChange={(e) => setCantidadSemestres(e.target.value)}
              />
            </div>
          </div>
          <p className="campo__ayuda">
            Según la fuente. El sistema no calcula un dato a partir del otro.
          </p>
        </div>

        <div className="malla-registro__trabajo">
          <div className="tarjeta formulario malla-editor">
            <h3 className="subtitulo">3. Materias por semestre</h3>
            <p className="campo__ayuda">
              El semestre es la ubicación en el plan, no el periodo en que se abre la materia. En
              cada materia, indique sus prerrequisitos según la fuente: las materias que deben estar
              aprobadas para cursarla. El sistema no los aplica a inscripciones ni a la oferta.
            </p>
            {semestresVisibles.length === 0 && (
              <p className="nota">Indique la cantidad de semestres para empezar.</p>
            )}
            {semestresVisibles.map((s) => {
              const lista = materias.filter((m) => m.semestre === s);
              const fuera = s > nSemestres;
              return (
                <fieldset
                  key={s}
                  className={`malla-editor__semestre${fuera ? ' malla-editor__semestre--fuera' : ''}`}
                >
                  <legend>
                    Semestre {s}
                    {fuera ? ' (fuera de la cantidad declarada)' : ''}
                  </legend>
                  {fuera && (
                    <p className="mensaje mensaje--aviso">
                      Este semestre supera la cantidad declarada: mueva o quite sus materias, o
                      aumente la cantidad de semestres.
                    </p>
                  )}
                  <ul className="malla-editor__lista">
                    {lista.map((m, i) => editorMateria(m, i + 1, `semestre ${s}`))}
                  </ul>
                  {!fuera && (
                    <button
                      type="button"
                      className="boton boton--secundario boton--pequeno"
                      onClick={() => agregar(s)}
                    >
                      Agregar materia al semestre {s}
                    </button>
                  )}
                </fieldset>
              );
            })}
            {semestresVisibles.length > 0 && (
              <fieldset className="malla-editor__semestre">
                <legend>Electivas sin semestre</legend>
                <p className="campo__ayuda">
                  Solo si la fuente no ubica la electiva en un semestre.
                </p>
                <ul className="malla-editor__lista">
                  {electivasSinSemestre.map((m, i) =>
                    editorMateria(m, i + 1, 'electivas sin semestre'),
                  )}
                </ul>
                <button
                  type="button"
                  className="boton boton--secundario boton--pequeno"
                  onClick={() => agregar(null)}
                >
                  Agregar electiva sin semestre
                </button>
              </fieldset>
            )}
          </div>

          <div className="tarjeta malla-registro__previa">
            {previa.materias.length === 0 && nSemestres === 0 ? (
              <p className="nota">La vista previa aparece al definir los semestres.</p>
            ) : (
              <VistaMalla detalle={previa} semestres={nSemestres} compacta />
            )}
          </div>
        </div>

        <MensajeError error={error} />
        <div className="formulario__acciones">
          <button
            type="submit"
            className="boton boton--primario"
            disabled={guardando || cargaDeshabilitada}
          >
            {guardando ? 'Guardando…' : 'Registrar versión'}
          </button>
          <button type="button" className="boton boton--secundario" onClick={onCancelar}>
            Cancelar
          </button>
        </div>
      </form>
    </div>
  );
}
