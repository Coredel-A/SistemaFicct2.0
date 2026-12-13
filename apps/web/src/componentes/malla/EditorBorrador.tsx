import { useCallback, useEffect, useMemo, useState } from 'react';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  descartarBorrador,
  guardarBorrador,
  obtenerAlcanceMalla,
  obtenerBorrador,
  obtenerConfiguracionDocumento,
  registrarBorrador,
  type AlcanceMalla,
  type Borrador,
  type ConfiguracionDocumentoMalla,
  type ContenidoBorrador,
  type DetalleMalla,
  type MateriaBorrador,
} from '../../api/malla.ts';
import { fechaHora } from '../../formato.ts';
import CajonFormulario from '../CajonFormulario.tsx';
import { Campo, Etiqueta } from '../comunes.tsx';
import EncabezadoPagina, { type Miga } from '../EncabezadoPagina.tsx';
import MensajeError from '../MensajeError.tsx';
import { useNavegacionModulo } from '../navegacion.tsx';
import useConfirmacion from '../useConfirmacion.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';
import { useNotificar } from '../useNotificar.ts';
import FormularioMateria from './FormularioMateria.tsx';
import HojaMalla from './HojaMalla.tsx';
import { faltantes, mallaDeBorrador, nombreDe, resumenPlan } from './modeloMalla.ts';
import VistaMalla from './VistaMalla.tsx';

/** Límites técnicos de captura; coinciden con la API. No son reglas académicas. */
const MAX_ANIOS = 15;
const MAX_SEMESTRES = 20;

type Panel = { tipo: 'datos' | 'registro' } | { tipo: 'materia'; materia: MateriaBorrador };

const materiaNueva = (semestre: number | null): MateriaBorrador => ({
  clave: `n${Date.now().toString(36)}${Math.random().toString(36).slice(2, 8)}`,
  sigla: '',
  nombre: '',
  semestre,
  electiva: false,
  grupoElectivo: null,
  area: null,
  mencion: null,
  porComprobar: false,
  prerrequisitos: [],
});

/**
 * Editor de un borrador de malla (CU-18; solo Director). Cada cambio se guarda al confirmarlo; si
 * otra ventana guardó antes, la API lo rechaza y hay que volver a abrir el borrador.
 */
export default function EditorBorrador({
  id,
  migas,
  onSesionTerminada,
}: Readonly<{ id: number; migas: Miga[]; onSesionTerminada: (e: ErrorApi) => void }>) {
  const { ir } = useNavegacionModulo();
  const notificar = useNotificar();
  const { confirmar, elemento } = useConfirmacion();
  const [borrador, setBorrador] = useState<Borrador>();
  const [alcance, setAlcance] = useState<AlcanceMalla>();
  const [panel, setPanel] = useState<Panel>();
  const [ocupado, setOcupado] = useState(false);
  const [imprimiendo, setImprimiendo] = useState(false);
  const { error, manejar, setError } = useManejoErrores(onSesionTerminada);
  const terminarImpresion = useCallback(() => setImprimiendo(false), []);

  useEffect(() => {
    let vigente = true;
    Promise.all([obtenerBorrador(id), obtenerAlcanceMalla()])
      .then(([b, a]) => {
        if (!vigente) return;
        setBorrador(b);
        setAlcance(a);
      })
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [id, manejar]);

  const contenido = borrador?.contenido;
  const malla = useMemo(() => contenido && mallaDeBorrador(contenido), [contenido]);

  if (!borrador || !contenido || !malla) {
    return (
      <div className="seccion">
        <EncabezadoPagina titulo="Borrador de malla" migas={migas} />
        {error ? <MensajeError error={error} /> : <p className="nota">Cargando…</p>}
      </div>
    );
  }

  async function guardar(cambio: Partial<ContenidoBorrador>) {
    if (!borrador || ocupado) return;
    setOcupado(true);
    setError(undefined);
    try {
      setBorrador(
        await guardarBorrador(id, borrador.resumen.version, { ...borrador.contenido, ...cambio }),
      );
      setPanel(undefined);
    } catch (e) {
      manejar(e);
    } finally {
      setOcupado(false);
    }
  }

  const { resumen } = borrador;
  const { materias } = contenido;
  const abrir = (p: Panel) => {
    setError(undefined);
    setPanel(p);
  };

  async function eliminar(clave: string) {
    const m = materias.find((x) => x.clave === clave);
    if (!m) return;
    const exigen = materias.filter((x) => x.prerrequisitos.some((p) => p.clave === clave)).length;
    const si = await confirmar({
      titulo: `¿Eliminar ${m.sigla || nombreDe(m)} del borrador?`,
      texto:
        exigen > 0
          ? `También se quita de los prerrequisitos de ${exigen === 1 ? '1 materia' : `${exigen} materias`}.`
          : 'No es prerrequisito de ninguna otra materia.',
      confirmar: 'Eliminar materia',
      peligro: true,
    });
    if (!si) return;
    await guardar({
      materias: materias
        .filter((x) => x.clave !== clave)
        .map((x) => ({
          ...x,
          prerrequisitos: x.prerrequisitos.filter((p) => p.clave !== clave),
        })),
    });
  }

  async function descartar() {
    const si = await confirmar({
      titulo: '¿Descartar este borrador?',
      texto: `Deja de mostrarse con sus ${materias.length} materias y no se puede recuperar desde el sistema.`,
      confirmar: 'Descartar borrador',
      peligro: true,
    });
    if (!si) return;
    try {
      await descartarBorrador(id);
      notificar('Borrador descartado.');
      ir('', { reemplazar: true });
    } catch (e) {
      manejar(e);
    }
  }

  const titulo = contenido.carreraNombre ?? 'Malla sin carrera';
  const descripcion = resumenPlan(contenido, materias.length);

  return (
    <div className="seccion">
      {elemento}
      <EncabezadoPagina
        titulo={titulo}
        migas={migas}
        sobretitulo={
          <>
            <Etiqueta tono="aviso">Borrador</Etiqueta>
            {resumen.basadaEnNumero !== null && `A partir de la versión ${resumen.basadaEnNumero}`}
            <span role="status">
              {ocupado ? 'Guardando…' : `Guardado · ${fechaHora(resumen.actualizadoEn)}`}
            </span>
          </>
        }
        descripcion={descripcion}
        acciones={
          <>
            <button
              type="button"
              className="boton boton--primario"
              onClick={() => abrir({ tipo: 'registro' })}
            >
              Registrar versión
            </button>
            <button
              type="button"
              className="boton boton--secundario"
              onClick={() => abrir({ tipo: 'datos' })}
            >
              Datos del plan
            </button>
            <button
              type="button"
              className="boton boton--secundario"
              onClick={() => setImprimiendo(true)}
            >
              Exportar a PDF
            </button>
            <button
              type="button"
              className="boton boton--secundario"
              onClick={() => void descartar()}
            >
              Descartar
            </button>
          </>
        }
      />
      {!panel && <MensajeError error={error} />}

      <VistaMalla
        malla={malla}
        edicion={{
          ocupado,
          onAgregar: (semestre) => abrir({ tipo: 'materia', materia: materiaNueva(semestre) }),
          onEditar: (clave) => {
            const materia = materias.find((m) => m.clave === clave);
            if (materia) abrir({ tipo: 'materia', materia });
          },
          onEliminar: (clave) => void eliminar(clave),
          onComprobar: (claves) =>
            void guardar({
              materias: materias.map((m) =>
                claves.includes(m.clave) ? { ...m, porComprobar: false } : m,
              ),
            }),
        }}
      />

      {imprimiendo && (
        <HojaMalla
          malla={malla}
          titulo={titulo}
          resumen={descripcion}
          marca="Borrador sin aprobar"
          onFin={terminarImpresion}
        />
      )}
      {panel?.tipo === 'materia' && (
        <FormularioMateria
          materia={panel.materia}
          materias={materias}
          semestres={contenido.cantidadSemestres ?? MAX_SEMESTRES}
          ocupado={ocupado}
          error={error}
          onGuardar={(m) =>
            void guardar({
              materias: materias.some((x) => x.clave === m.clave)
                ? materias.map((x) => (x.clave === m.clave ? m : x))
                : [...materias, m],
            })
          }
          onCerrar={() => setPanel(undefined)}
        />
      )}
      {panel?.tipo === 'datos' && (
        <FormularioDatos
          contenido={contenido}
          alcance={alcance}
          ocupado={ocupado}
          error={error}
          onGuardar={(c) => void guardar(c)}
          onCerrar={() => setPanel(undefined)}
        />
      )}
      {panel?.tipo === 'registro' && (
        <FormularioRegistro
          borrador={borrador}
          alcance={alcance}
          onCerrar={() => setPanel(undefined)}
          onRegistrada={(d) => {
            notificar(`Se registró la versión ${d.version.numero}.`);
            ir(`/${d.version.id}`, { reemplazar: true });
          }}
          onSesionTerminada={onSesionTerminada}
        />
      )}
    </div>
  );
}

/** Datos declarados del plan. Años y semestres son independientes: ninguno se calcula del otro. */
function FormularioDatos({
  contenido,
  alcance,
  ocupado,
  error,
  onGuardar,
  onCerrar,
}: Readonly<{
  contenido: ContenidoBorrador;
  alcance?: AlcanceMalla;
  ocupado: boolean;
  error?: Parameters<typeof CajonFormulario>[0]['error'];
  onGuardar: (c: Partial<ContenidoBorrador>) => void;
  onCerrar: () => void;
}>) {
  const restringido = alcance?.restringido === true;
  const [inicial] = useState(() => ({
    carreraCodigo: (restringido ? alcance.carreraCodigo : contenido.carreraCodigo) ?? '',
    carreraNombre: (restringido ? alcance.carreraNombre : contenido.carreraNombre) ?? '',
    planCodigo: contenido.planCodigo ?? '',
    vigenteDesde: contenido.vigenteDesde ?? '',
    duracionAnios: String(contenido.duracionAnios ?? ''),
    cantidadSemestres: String(contenido.cantidadSemestres ?? ''),
  }));
  const [d, setD] = useState(inicial);
  const campo = (k: keyof typeof inicial) => ({
    value: d[k],
    onChange: (e: { target: { value: string } }) => setD({ ...d, [k]: e.target.value }),
  });
  return (
    <CajonFormulario
      titulo="Datos del plan"
      sucio={JSON.stringify(d) !== JSON.stringify(inicial)}
      ocupado={ocupado}
      error={error}
      textoEnviar="Guardar datos"
      onEnviar={() =>
        onGuardar({
          carreraCodigo: d.carreraCodigo.trim() || null,
          carreraNombre: d.carreraNombre.trim() || null,
          planCodigo: d.planCodigo.trim() || null,
          vigenteDesde: d.vigenteDesde || null,
          duracionAnios: Number(d.duracionAnios) || null,
          cantidadSemestres: Number(d.cantidadSemestres) || null,
        })
      }
      onCerrar={onCerrar}
    >
      <div className="rejilla-campos">
        <Campo id="plan-carrera-codigo" etiqueta="Código de carrera">
          <input
            id="plan-carrera-codigo"
            maxLength={20}
            readOnly={restringido}
            {...campo('carreraCodigo')}
          />
        </Campo>
        <Campo id="plan-carrera-nombre" etiqueta="Nombre de la carrera">
          <input
            id="plan-carrera-nombre"
            maxLength={200}
            readOnly={restringido}
            {...campo('carreraNombre')}
          />
        </Campo>
        <Campo
          id="plan-codigo"
          etiqueta="Código del plan"
          ayuda={
            restringido
              ? `Planes habilitados para registrar: ${alcance.planes.join(', ')}. Un código nuevo se habilita en la configuración del sistema.`
              : undefined
          }
        >
          <input id="plan-codigo" maxLength={40} list="plan-codigos" {...campo('planCodigo')} />
          <datalist id="plan-codigos">
            {alcance?.planes.map((p) => (
              <option key={p} value={p} />
            ))}
          </datalist>
        </Campo>
        <Campo id="plan-vigencia" etiqueta="Vigente desde, según la fuente" opcional>
          <input id="plan-vigencia" type="date" {...campo('vigenteDesde')} />
        </Campo>
        <Campo id="plan-anios" etiqueta="Duración (años)">
          <input
            id="plan-anios"
            type="number"
            min={1}
            max={MAX_ANIOS}
            {...campo('duracionAnios')}
          />
        </Campo>
        <Campo id="plan-semestres" etiqueta="Cantidad de semestres">
          <input
            id="plan-semestres"
            type="number"
            min={1}
            max={MAX_SEMESTRES}
            {...campo('cantidadSemestres')}
          />
        </Campo>
      </div>
    </CajonFormulario>
  );
}

/** Paso final: el plan ya está aprobado fuera del sistema y se registra con su documento. */
function FormularioRegistro({
  borrador,
  alcance,
  onCerrar,
  onRegistrada,
  onSesionTerminada,
}: Readonly<{
  borrador: Borrador;
  alcance?: AlcanceMalla;
  onCerrar: () => void;
  onRegistrada: (d: DetalleMalla) => void;
  onSesionTerminada: (e: ErrorApi) => void;
}>) {
  const [configuracion, setConfiguracion] = useState<ConfiguracionDocumentoMalla>();
  const [documento, setDocumento] = useState<File>();
  const [enviando, setEnviando] = useState(false);
  const { error, manejar, setError } = useManejoErrores(onSesionTerminada);
  const falta = faltantes(borrador.contenido, alcance);
  const deshabilitada = configuracion?.cargaHabilitada === false;

  useEffect(() => {
    let vigente = true;
    obtenerConfiguracionDocumento()
      .then((c) => vigente && setConfiguracion(c))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [manejar]);

  async function enviar() {
    if (!documento) {
      setError({ mensaje: 'Adjunte el documento aprobado.', detalles: [] });
      return;
    }
    setEnviando(true);
    setError(undefined);
    try {
      onRegistrada(
        await registrarBorrador(borrador.resumen.id, borrador.resumen.version, documento),
      );
    } catch (e) {
      manejar(e);
      setEnviando(false);
    }
  }

  return (
    <CajonFormulario
      titulo="Registrar versión"
      subtitulo="La versión registrada no se modifica después. Si ya había una, se conserva."
      sucio={documento !== undefined && !enviando}
      ocupado={enviando}
      habilitado={falta.length === 0 && !deshabilitada}
      error={error}
      textoEnviar="Registrar versión"
      onEnviar={() => void enviar()}
      onCerrar={onCerrar}
    >
      {falta.length > 0 && (
        <div className="mensaje mensaje--aviso">
          <p>Antes de registrar, complete:</p>
          <ul>
            {falta.map((f) => (
              <li key={f}>{f}</li>
            ))}
          </ul>
        </div>
      )}
      {deshabilitada ? (
        <p className="mensaje mensaje--aviso" role="status">
          La carga de documentos está deshabilitada hasta aprobar la retención y los respaldos; por
          eso no se pueden registrar versiones nuevas.
        </p>
      ) : (
        <Campo
          id="malla-documento"
          etiqueta="Documento aprobado"
          ayuda={
            <>
              Resolución u otro documento que respalda el plan
              {configuracion &&
                ` (${configuracion.extensiones.join(', ').toUpperCase()}; máximo ${Number((configuracion.tamanoMaximoBytes / 1024 ** 2).toFixed(2))} MiB)`}
              . El registro no acredita que sea la malla oficial vigente.
            </>
          }
        >
          <input
            id="malla-documento"
            type="file"
            aria-required="true"
            accept={configuracion?.extensiones.map((x) => `.${x}`).join(',')}
            aria-describedby="malla-documento-ayuda"
            onChange={(e) => setDocumento(e.target.files?.[0])}
          />
        </Campo>
      )}
    </CajonFormulario>
  );
}
