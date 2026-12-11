import { useEffect, useMemo, useState, type FormEvent } from 'react';
import type { ErrorApi } from '../../api/cliente.ts';
import { docentesActivosPorId } from '../../api/docentes.ts';
import {
  todasLasMallas,
  obtenerMalla,
  type MateriaMalla,
  type ResumenMalla,
} from '../../api/malla.ts';
import {
  datosTipo,
  ETIQUETA_APLICA_A,
  obtenerConfiguracionDocumentoMesas,
  registrarMesa,
  registrarVersionMesa,
  type AplicaA,
  type ConfiguracionDocumentoMesas,
  type DetalleMesaCurso,
  type NuevaSesionMesa,
  type TipoMesaCurso,
} from '../../api/mesas.ts';
import { tamano } from '../../formato.ts';
import EncabezadoPagina, { type Miga } from '../EncabezadoPagina.tsx';
import MensajeError from '../MensajeError.tsx';
import { useAvisoCambios } from '../navegacion.tsx';
import { hora, minutos } from '../oferta/horario.ts';
import { useManejoErrores } from '../useManejoErrores.ts';
import BuscadorDocentes, { type OpcionDocente } from '../BuscadorDocentes.tsx';
import { diaSemanaDe, nombreDiaDe } from './fechas.ts';
import type { DatosImprimibles } from './imprimible.ts';
import VistaImprimible from './VistaImprimible.tsx';

interface Props {
  tipo: TipoMesaCurso;
  /** Si se indica, se registra una versión nueva de ese registro partiendo de la versión mostrada. */
  base?: DetalleMesaCurso;
  onRegistrada: (d: DetalleMesaCurso) => void;
  onCancelar: () => void;
  migas?: Miga[];
  onSesionTerminada: (error: ErrorApi) => void;
}

interface SesionEditable {
  clave: string;
  materiaSigla: string;
  fecha: string;
  horaInicio: string;
  horaFin: string;
  aula: string;
  aplicaA: AplicaA;
  docentes: OpcionDocente[];
}

let siguienteClave = 0;
const nuevaClave = () => `m${++siguienteClave}`;

const nuevaSesion = (): SesionEditable => ({
  clave: nuevaClave(),
  materiaSigla: '',
  fecha: '',
  horaInicio: '',
  horaFin: '',
  aula: '',
  aplicaA: 'TODOS',
  docentes: [],
});

/** Copia las sesiones de la versión mostrada; se registrarán como una versión nueva. */
function sesionesDesde(base: DetalleMesaCurso | undefined): SesionEditable[] {
  return (base?.seleccionada.sesiones ?? []).map((s) => ({
    clave: nuevaClave(),
    materiaSigla: s.materiaSigla,
    fecha: s.fecha ?? '',
    horaInicio: s.horaInicio ? hora(s.horaInicio) : '',
    horaFin: s.horaFin ? hora(s.horaFin) : '',
    aula: s.aula ?? '',
    aplicaA: s.aplicaA,
    docentes: s.docentes.map((d) => ({ id: d.id, nombreCompleto: d.nombreCompleto })),
  }));
}

/**
 * Registro de una mesa examinadora, mesa extraordinaria o curso de verano, o de una versión nueva
 * (MOD-07; RF-19, CU-19 parciales). Las materias se eligen de la malla (MOD-08) y los docentes se
 * buscan por nombre en el directorio activo (MOD-09); nunca se copian de la oferta. La mesa
 * extraordinaria exige el documento que la autoriza; en el curso de verano, horario y docentes son
 * opcionales. Nada se publica ni se envía.
 */
export default function FormularioMesa({
  tipo,
  base,
  onRegistrada,
  onCancelar,
  migas,
  onSesionTerminada,
}: Readonly<Props>) {
  const flujo = datosTipo(base?.registro.tipo ?? tipo);
  const documentoActual = base?.historial.find(
    (h) => h.numero === base.registro.ultimaVersion,
  )?.documento;
  const [periodo, setPeriodo] = useState('');
  const [mallaId, setMallaId] = useState(base ? String(base.registro.mallaVersionId) : '');
  const [motivo, setMotivo] = useState('');
  const [documento, setDocumento] = useState<File>();
  const [sesiones, setSesiones] = useState<SesionEditable[]>(() =>
    base ? sesionesDesde(base) : [nuevaSesion()],
  );
  const [mallas, setMallas] = useState<ResumenMalla[]>();
  const [cargadas, setCargadas] = useState<{ mallaId: string; materias: MateriaMalla[] }>();
  const materias = cargadas?.mallaId === mallaId ? cargadas.materias : undefined;
  const [configuracion, setConfiguracion] = useState<ConfiguracionDocumentoMesas>();
  // Al copiar una versión se comprueba qué docentes siguen activos; los demás se quitan.
  const [docentesRevisados, setDocentesRevisados] = useState(!base);
  const [quitados, setQuitados] = useState(0);
  const [previa, setPrevia] = useState(false);
  const [enviando, setEnviando] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);
  const [sesionesIniciales] = useState(() => JSON.stringify(sesiones));
  const { aviso, liberar } = useAvisoCambios(
    periodo !== '' ||
      motivo !== '' ||
      documento !== undefined ||
      JSON.stringify(sesiones) !== sesionesIniciales,
  );

  useEffect(() => {
    let vigente = true;
    const copiados = (base?.seleccionada.sesiones ?? []).flatMap((s) =>
      s.docentes.map((d) => d.id),
    );
    Promise.all([
      base ? Promise.resolve(undefined) : todasLasMallas(),
      copiados.length > 0 ? docentesActivosPorId(copiados) : Promise.resolve(undefined),
      flujo.exigeDocumento ? obtenerConfiguracionDocumentoMesas() : Promise.resolve(undefined),
    ])
      .then(([m, activosCopiados, c]) => {
        if (!vigente) return;
        if (m) setMallas(m);
        if (activosCopiados) {
          const activos = new Set(activosCopiados.map((d) => d.id));
          setSesiones((ss) =>
            ss.map((s) => ({ ...s, docentes: s.docentes.filter((d) => activos.has(d.id)) })),
          );
          setQuitados(copiados.filter((id) => !activos.has(id)).length);
        }
        setDocentesRevisados(true);
        if (c) setConfiguracion(c);
      })
      .catch((e: unknown) => {
        if (vigente) manejar(e);
      });
    return () => {
      vigente = false;
    };
  }, [base, flujo.exigeDocumento, manejar]);

  useEffect(() => {
    if (!mallaId) return;
    let vigente = true;
    obtenerMalla(Number(mallaId))
      .then((d) => {
        if (vigente) setCargadas({ mallaId, materias: d.materias });
      })
      .catch((e: unknown) => {
        if (vigente) manejar(e);
      });
    return () => {
      vigente = false;
    };
  }, [mallaId, manejar]);

  const porSigla = useMemo(
    () => new Map((materias ?? []).map((m) => [m.sigla.toUpperCase(), m])),
    [materias],
  );
  const carreraNombre =
    base?.registro.carreraNombre ??
    mallas?.find((m) => String(m.id) === mallaId)?.carreraNombre ??
    '';
  const cargaDeshabilitada = flujo.exigeDocumento && configuracion?.cargaHabilitada === false;

  function cambiar(clave: string, cambio: Partial<SesionEditable>) {
    setSesiones((ss) => ss.map((s) => (s.clave === clave ? { ...s, ...cambio } : s)));
  }

  function ordenarPorFecha() {
    setSesiones((ss) =>
      [...ss].sort(
        (a, b) =>
          a.fecha.localeCompare(b.fecha) ||
          a.horaInicio.localeCompare(b.horaInicio) ||
          a.materiaSigla.localeCompare(b.materiaSigla),
      ),
    );
  }

  function problemas(): string[] {
    const lista: string[] = [];
    if (flujo.exigeDocumento && !base && !documento) {
      lista.push('Adjunte el documento que autoriza este proceso.');
    }
    sesiones.forEach((s, i) => {
      const nombre = `Sesión ${i + 1}${s.materiaSigla ? ` (${s.materiaSigla})` : ''}`;
      if (!s.materiaSigla) lista.push(`${nombre}: elija la materia.`);
      else if (materias && !porSigla.has(s.materiaSigla.toUpperCase())) {
        lista.push(`${nombre}: la materia no pertenece a la malla.`);
      }
      if ((flujo.exigeHorario || s.fecha) && diaSemanaDe(s.fecha) === null) {
        lista.push(`${nombre}: indique una fecha válida.`);
      }
      if (!s.horaInicio && (flujo.exigeHorario || s.horaFin)) {
        lista.push(`${nombre}: indique la hora de inicio.`);
      }
      if (s.horaInicio && s.horaFin && minutos(s.horaFin) <= minutos(s.horaInicio)) {
        lista.push(`${nombre}: la hora de fin debe ser posterior a la de inicio.`);
      }
    });
    return lista;
  }

  async function enviar(e: FormEvent) {
    e.preventDefault();
    if (sesiones.length === 0) {
      setError({ mensaje: 'Agregue al menos una sesión.', detalles: [] });
      return;
    }
    if (!docentesRevisados) {
      setError({
        mensaje: 'Aún se está comprobando qué docentes copiados siguen activos.',
        detalles: [],
      });
      return;
    }
    const detalles = problemas();
    if (detalles.length > 0) {
      setError({ mensaje: 'Revise los datos antes de registrar.', detalles });
      return;
    }
    const datosSesiones: NuevaSesionMesa[] = sesiones.map((s) => ({
      materiaSigla: s.materiaSigla,
      fecha: s.fecha || null,
      horaInicio: s.horaInicio || null,
      horaFin: s.horaFin || null,
      aula: s.aula.trim() || null,
      aplicaA: s.aplicaA,
      docenteIds: s.docentes.map((d) => d.id),
    }));
    setEnviando(true);
    setError(undefined);
    try {
      const registrado = base
        ? await registrarVersionMesa(
            base.registro.id,
            {
              basadaEnNumero: base.registro.ultimaVersion,
              motivoCambio: motivo.trim(),
              sesiones: datosSesiones,
            },
            documento,
          )
        : await registrarMesa(
            {
              tipo: flujo.tipo,
              periodo: periodo.trim(),
              mallaVersionId: Number(mallaId),
              sesiones: datosSesiones,
            },
            documento,
          );
      liberar();
      onRegistrada(registrado);
    } catch (err) {
      manejar(err);
      setEnviando(false);
    }
  }

  const imprimibles: DatosImprimibles = {
    tipoNombre: flujo.nombre,
    carreraNombre,
    periodo: base?.registro.periodo ?? periodo.trim(),
    version: null,
    estado: 'BORRADOR',
    documento: flujo.exigeDocumento
      ? (documento?.name ?? documentoActual?.nombre ?? 'sin adjuntar')
      : null,
    sesiones: sesiones.map((s) => ({
      clave: s.clave,
      materiaSigla: s.materiaSigla,
      materiaNombre: porSigla.get(s.materiaSigla.toUpperCase())?.nombre ?? '',
      fecha: s.fecha,
      horaInicio: s.horaInicio,
      horaFin: s.horaFin || null,
      aula: s.aula.trim() || null,
      aplicaA: s.aplicaA,
      docentes: s.docentes.map((d) => d.nombreCompleto),
    })),
  };

  const minusculas = flujo.nombre.toLowerCase();
  return (
    <div className="seccion">
      {aviso}
      <EncabezadoPagina
        migas={migas}
        titulo={
          base
            ? `Registrar versión nueva: ${minusculas} ${base.registro.periodo}`
            : `Registrar ${minusculas}`
        }
        descripcion={`Registre las materias y sesiones con los datos disponibles. Queda como borrador para revisión: no se publica ni se envía, y la inscripción se realiza en CPD.${
          flujo.exigeHorario ? '' : ' La fecha, la hora y los docentes pueden quedar por definir.'
        }`}
      />
      {base && (
        <p className="mensaje mensaje--info">
          Se copiaron las {base.seleccionada.sesiones.length} sesiones de la versión{' '}
          {base.seleccionada.version.numero}. Al registrar se creará la versión{' '}
          {base.registro.ultimaVersion + 1}; las versiones anteriores se conservan sin cambios.
          {quitados > 0 &&
            ` Se quitaron ${quitados} ${quitados === 1 ? 'docente que ya no figura' : 'docentes que ya no figuran'} como activos.`}
        </p>
      )}

      <form className="mesa-registro" onSubmit={enviar}>
        <div className="tarjeta formulario formulario--ancho">
          <div className="rejilla-campos">
            {!base && (
              <>
                <div className="campo">
                  <label htmlFor="mesa-periodo">Periodo</label>
                  <input
                    id="mesa-periodo"
                    required
                    maxLength={20}
                    placeholder="p. ej. 2-2026"
                    value={periodo}
                    onChange={(e) => setPeriodo(e.target.value)}
                  />
                </div>
                <div className="campo">
                  <label htmlFor="mesa-malla">Versión de malla</label>
                  <select
                    id="mesa-malla"
                    required
                    value={mallaId}
                    onChange={(e) => setMallaId(e.target.value)}
                  >
                    <option value="">{mallas ? 'Elija una versión' : 'Cargando…'}</option>
                    {mallas?.map((m) => (
                      <option key={m.id} value={m.id}>
                        {m.carreraCodigo} · versión {m.numero} ({m.materias} materias)
                      </option>
                    ))}
                  </select>
                </div>
              </>
            )}
            {base && (
              <div className="campo campo--completo">
                <label htmlFor="mesa-motivo">Motivo del cambio</label>
                <input
                  id="mesa-motivo"
                  required
                  maxLength={500}
                  placeholder="Qué cambia respecto de la versión anterior"
                  value={motivo}
                  onChange={(e) => setMotivo(e.target.value)}
                />
              </div>
            )}
            {flujo.exigeDocumento && (
              <div className="campo campo--completo">
                <label htmlFor="mesa-documento">
                  Documento de autorización{base ? ' (opcional)' : ''}
                </label>
                <input
                  id="mesa-documento"
                  type="file"
                  disabled={cargaDeshabilitada}
                  accept={configuracion?.extensiones.map((x) => `.${x}`).join(',')}
                  onChange={(e) => setDocumento(e.target.files?.[0])}
                />
                <span className="campo__ayuda">
                  Documento donde se autoriza la {minusculas}
                  {configuracion
                    ? ` (${configuracion.extensiones.join(', ').toUpperCase()}; máximo ${tamano(configuracion.tamanoMaximoBytes)})`
                    : ''}
                  .
                  {base &&
                    documentoActual &&
                    ` Si no adjunta uno nuevo, se conserva «${documentoActual.nombre}».`}
                </span>
                {cargaDeshabilitada && (
                  <p className="campo__aviso" role="alert">
                    La carga de documentos está deshabilitada hasta aprobar la retención y los
                    respaldos (DEC-T-002); por ahora no se puede registrar este proceso.
                  </p>
                )}
              </div>
            )}
          </div>
        </div>

        <div className="seccion__encabezado seccion__encabezado--acciones">
          <h2>Sesiones ({sesiones.length})</h2>
          <button
            type="button"
            className="boton boton--secundario"
            disabled={sesiones.length < 2}
            onClick={ordenarPorFecha}
          >
            Ordenar por fecha y hora
          </button>
        </div>
        {!mallaId && (
          <p className="nota">Elija primero la versión de malla para ver las materias.</p>
        )}

        {sesiones.map((s, i) => {
          const nombre = `sesión ${i + 1}`;
          const materia = porSigla.get(s.materiaSigla.toUpperCase());
          return (
            <fieldset key={s.clave} className="tarjeta mesa-sesion">
              <legend>
                Sesión {i + 1}
                {materia ? ` · ${materia.sigla} · ${materia.nombre}` : ''}
              </legend>
              <div className="mesa-sesion__campos">
                <div className="campo">
                  <label htmlFor={`${s.clave}-materia`}>Materia</label>
                  <select
                    id={`${s.clave}-materia`}
                    aria-label={`Materia de la ${nombre}`}
                    value={s.materiaSigla}
                    disabled={!materias}
                    onChange={(e) => cambiar(s.clave, { materiaSigla: e.target.value })}
                  >
                    <option value="">{materias ? 'Elija una materia' : 'Cargando…'}</option>
                    {materias?.map((m) => (
                      <option key={m.id} value={m.sigla}>
                        {m.sigla} · {m.nombre}
                      </option>
                    ))}
                  </select>
                </div>
                <div className="campo">
                  <label htmlFor={`${s.clave}-fecha`}>
                    Fecha{flujo.exigeHorario ? '' : ' (opcional)'}
                  </label>
                  <input
                    id={`${s.clave}-fecha`}
                    type="date"
                    aria-label={`Fecha de la ${nombre}`}
                    value={s.fecha}
                    onChange={(e) => cambiar(s.clave, { fecha: e.target.value })}
                  />
                  <span className="campo__ayuda" aria-live="polite">
                    {nombreDiaDe(s.fecha)
                      ? `Día: ${nombreDiaDe(s.fecha)} (según la fecha)`
                      : 'El día se deriva de la fecha.'}
                  </span>
                </div>
                <div className="campo">
                  <label htmlFor={`${s.clave}-inicio`}>
                    Hora de inicio{flujo.exigeHorario ? '' : ' (opcional)'}
                  </label>
                  <input
                    id={`${s.clave}-inicio`}
                    type="time"
                    step={300}
                    aria-label={`Hora de inicio de la ${nombre}`}
                    value={s.horaInicio}
                    onChange={(e) => cambiar(s.clave, { horaInicio: e.target.value })}
                  />
                </div>
                <div className="campo">
                  <label htmlFor={`${s.clave}-fin`}>Hora de fin (opcional)</label>
                  <input
                    id={`${s.clave}-fin`}
                    type="time"
                    step={300}
                    aria-label={`Hora de fin de la ${nombre}`}
                    value={s.horaFin}
                    onChange={(e) => cambiar(s.clave, { horaFin: e.target.value })}
                  />
                </div>
                <div className="campo">
                  <label htmlFor={`${s.clave}-aula`}>Aula (opcional)</label>
                  <input
                    id={`${s.clave}-aula`}
                    maxLength={100}
                    aria-label={`Aula de la ${nombre}`}
                    value={s.aula}
                    onChange={(e) => cambiar(s.clave, { aula: e.target.value })}
                  />
                </div>
                <fieldset className="campo mesa-sesion__aplica">
                  <legend>Dirigida a</legend>
                  {(['TODOS', 'REPITENTES'] as AplicaA[]).map((valor) => (
                    <label key={valor} className="casilla">
                      <input
                        type="radio"
                        name={`${s.clave}-aplica`}
                        aria-label={`${ETIQUETA_APLICA_A[valor]} en la ${nombre}`}
                        checked={s.aplicaA === valor}
                        onChange={() => cambiar(s.clave, { aplicaA: valor })}
                      />
                      {ETIQUETA_APLICA_A[valor]}
                    </label>
                  ))}
                </fieldset>
              </div>

              <div className="campo mesa-sesion__docentes">
                <span className="mesa-sesion__etiqueta">Docentes</span>
                <BuscadorDocentes
                  elegidos={s.docentes}
                  onCambiar={(elegidos) => cambiar(s.clave, { docentes: elegidos })}
                  etiqueta={`Docentes de la ${nombre}`}
                />
              </div>

              <div className="oferta-grupo__acciones">
                <button
                  type="button"
                  className="boton boton--peligro boton--pequeno"
                  onClick={() => setSesiones((ss) => ss.filter((x) => x.clave !== s.clave))}
                >
                  Quitar sesión <span className="solo-lector">{i + 1}</span>
                </button>
              </div>
            </fieldset>
          );
        })}
        <div>
          <button
            type="button"
            className="boton boton--secundario"
            disabled={sesiones.length >= 300}
            onClick={() => setSesiones((ss) => [...ss, nuevaSesion()])}
          >
            Agregar sesión
          </button>
        </div>

        <div className="tarjeta">
          <button
            type="button"
            className="boton boton--secundario"
            aria-expanded={previa}
            onClick={() => setPrevia((v) => !v)}
          >
            {previa ? 'Ocultar vista previa' : 'Ver vista previa'}
          </button>
          {previa && <VistaImprimible datos={imprimibles} />}
        </div>

        <MensajeError error={error} />
        <div className="formulario__acciones">
          <button
            type="submit"
            className="boton boton--primario"
            disabled={enviando || cargaDeshabilitada}
          >
            {enviando ? 'Registrando…' : base ? 'Registrar versión nueva' : 'Registrar'}
          </button>
          <button type="button" className="boton boton--secundario" onClick={onCancelar}>
            Cancelar
          </button>
        </div>
      </form>
    </div>
  );
}
