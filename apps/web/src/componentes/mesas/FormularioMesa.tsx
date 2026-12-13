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
  obtenerConfiguracionDocumentoMesas,
  registrarMesa,
  registrarVersionMesa,
  type ConfiguracionDocumentoMesas,
  type DetalleMesaCurso,
  type NuevaSesionMesa,
  type TipoMesaCurso,
} from '../../api/mesas.ts';
import { tamano } from '../../formato.ts';
import { Campo, Datos, Etiqueta } from '../comunes.tsx';
import EncabezadoPagina, { type Miga } from '../EncabezadoPagina.tsx';
import MensajeError from '../MensajeError.tsx';
import { useAvisoCambios } from '../navegacion.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';
import { useNotificar } from '../useNotificar.ts';
import EditorSesiones from './EditorSesiones.tsx';
import type { DatosImprimibles } from './imprimible.ts';
import PanelVistaPrevia from './PanelVistaPrevia.tsx';
import {
  nuevaSesion,
  resumenEstados,
  revisar,
  sesionesDesde,
  type SesionEditable,
} from './sesiones.ts';

/** Ancho desde el que el documento cabe junto a las sesiones (el mismo de `index.css`). */
const ANCHO_DOS_COLUMNAS = 1100;

/** Situación de la vista previa y la clase que distribuye la pantalla. */
const DISTRIBUCION = {
  OCULTA: 'mesa-trabajo',
  AL_LADO: 'mesa-trabajo mesa-trabajo--al-lado',
  AMPLIADA: 'mesa-trabajo',
};

interface Props {
  tipo: TipoMesaCurso;
  /** Si se indica, se registra una versión nueva de ese registro partiendo de la versión mostrada. */
  base?: DetalleMesaCurso;
  onRegistrada: (d: DetalleMesaCurso) => void;
  onCancelar: () => void;
  migas?: Miga[];
  onSesionTerminada: (error: ErrorApi) => void;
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
  const [abierta, setAbierta] = useState<string | undefined>(() => sesiones[0]?.clave);
  const [enfocar, setEnfocar] = useState<{ clave: string }>();
  // Desde el primer intento de registrar, lo que falta se marca como error.
  const [intento, setIntento] = useState(false);
  const [previa, setPrevia] = useState<keyof typeof DISTRIBUCION>(() =>
    window.innerWidth >= ANCHO_DOS_COLUMNAS ? 'AL_LADO' : 'OCULTA',
  );
  const notificar = useNotificar();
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

  const revisiones = revisar(sesiones, {
    exigeHorario: flujo.exigeHorario,
    siglas: materias && new Set(porSigla.keys()),
    intento,
  });

  /** Corregir retira la lista de errores anterior; lo que siga mal queda señalado en su campo. */
  function cambiarSesiones(cambio: (ss: SesionEditable[]) => SesionEditable[]) {
    setSesiones(cambio);
    setError(undefined);
  }

  function abrirYEnfocar(clave: string) {
    setAbierta(clave);
    setEnfocar({ clave });
  }

  function problemas(): string[] {
    const lista: string[] = [];
    if (flujo.exigeDocumento && !base && !documento) {
      lista.push('Adjunte el documento que autoriza este proceso.');
    }
    sesiones.forEach((s, i) => {
      const nombre = `Sesión ${i + 1}${s.materiaSigla ? ` (${s.materiaSigla})` : ''}`;
      for (const p of revisiones.get(s.clave)?.problemas ?? []) lista.push(`${nombre}: ${p.texto}`);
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
      setIntento(true);
      const primera = sesiones.find((s) => revisiones.get(s.clave)?.problemas.length);
      if (primera) {
        if (previa === 'AMPLIADA') setPrevia('AL_LADO');
        abrirYEnfocar(primera.clave);
      }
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
      notificar(
        base
          ? `Versión ${registrado.registro.ultimaVersion} registrada como borrador.`
          : `${flujo.nombre}: registro guardado como borrador.`,
      );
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
        sobretitulo={<Etiqueta tono="neutra">Borrador sin registrar</Etiqueta>}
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
        <section className="tarjeta mesa-general" aria-labelledby="titulo-general">
          <h2 id="titulo-general">Información general</h2>
          {base && (
            <Datos
              columnas
              filas={[
                ['Periodo', base.registro.periodo],
                ['Carrera', base.registro.carreraNombre],
                [
                  'Versión de malla',
                  `${base.registro.carreraCodigo} · versión ${base.registro.mallaNumero}`,
                ],
              ]}
            />
          )}
          <div className="rejilla-campos">
            {!base && (
              <>
                <Campo id="mesa-periodo" etiqueta="Periodo">
                  <input
                    id="mesa-periodo"
                    required
                    maxLength={20}
                    placeholder="p. ej. 2-2026"
                    value={periodo}
                    onChange={(e) => setPeriodo(e.target.value)}
                  />
                </Campo>
                <Campo id="mesa-malla" etiqueta="Versión de malla" ayuda={carreraNombre}>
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
                </Campo>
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
                  onChange={(e) => {
                    setDocumento(e.target.files?.[0]);
                    setError(undefined);
                  }}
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
                    respaldos; por ahora no se puede registrar este proceso.
                  </p>
                )}
              </div>
            )}
          </div>
        </section>

        <div className={DISTRIBUCION[previa]}>
          <div hidden={previa === 'AMPLIADA'}>
            <EditorSesiones
              sesiones={sesiones}
              onCambiar={cambiarSesiones}
              revisiones={revisiones}
              abierta={abierta}
              onAbrir={setAbierta}
              enfocar={enfocar}
              onEnfocar={abrirYEnfocar}
              intento={intento}
              exigeHorario={flujo.exigeHorario}
              mallaElegida={mallaId !== ''}
              materias={materias}
              previaVisible={previa !== 'OCULTA'}
              onAlternarPrevia={() => setPrevia((x) => (x === 'OCULTA' ? 'AL_LADO' : 'OCULTA'))}
            />
          </div>
          {previa !== 'OCULTA' && (
            <PanelVistaPrevia
              datos={imprimibles}
              resaltada={abierta}
              ampliada={previa === 'AMPLIADA'}
              onAmpliar={() => setPrevia((x) => (x === 'AMPLIADA' ? 'AL_LADO' : 'AMPLIADA'))}
            />
          )}
        </div>

        <div className="barra-registro">
          <MensajeError error={error} />
          <p className="nota" aria-live="polite">
            {sesiones.length === 0 ? 'Sin sesiones' : resumenEstados(revisiones.values())}
          </p>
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
        </div>
      </form>
    </div>
  );
}
