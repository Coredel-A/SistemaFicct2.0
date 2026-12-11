import { useEffect, useState } from 'react';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  anularEquivalencia,
  listarEquivalencias,
  listarMallas,
  obtenerMalla,
  registrarEquivalencia,
  type DetalleMalla,
  type Equivalencia,
  type MateriaDePlan,
  type MateriaMalla,
  type ResumenMalla,
} from '../../api/malla.ts';
import { todasLasPaginas } from '../../api/paginacion.ts';
import { fechaHora } from '../../formato.ts';
import CajonFormulario from '../CajonFormulario.tsx';
import { Campo, EstadoVacio, Etiqueta } from '../comunes.tsx';
import MensajeError from '../MensajeError.tsx';
import TablaDatos from '../TablaDatos.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';
import { useNotificar } from '../useNotificar.ts';

interface Props {
  detalle: DetalleMalla;
  puedeAdministrar: boolean;
  onSesionTerminada: (error: ErrorApi) => void;
}

/**
 * Equivalencias directas entre materias de esta versión y de otro plan de la misma carrera (RF-20,
 * CU-20; validado el 2026-12-11). Cada una con su resolución. Las registra y anula el Director; el
 * sistema no las aplica a estudiantes.
 */
export default function EquivalenciasMalla({
  detalle,
  puedeAdministrar,
  onSesionTerminada,
}: Readonly<Props>) {
  const notificar = useNotificar();
  const versionId = detalle.version.id;
  const [cargadas, setCargadas] = useState<{ version: number; lista: Equivalencia[] }>();
  const [registrando, setRegistrando] = useState(false);
  const [anulando, setAnulando] = useState<Equivalencia>();
  const { error, manejar } = useManejoErrores(onSesionTerminada);
  const lista = cargadas?.version === versionId ? cargadas.lista : undefined;

  useEffect(() => {
    let vigente = true;
    listarEquivalencias(versionId)
      .then((l) => vigente && setCargadas({ version: versionId, lista: l }))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [versionId, manejar]);

  function reemplazar(nueva: Equivalencia) {
    setCargadas((actual) => {
      const previas = (actual?.lista ?? []).filter((e) => e.id !== nueva.id);
      return { version: versionId, lista: [...previas, nueva] };
    });
  }

  const sinPlan = detalle.version.planCodigo === null;

  return (
    <section className="detalle__bloque" aria-labelledby="titulo-equivalencias">
      <div className="tarjeta__cabecera">
        <h2 id="titulo-equivalencias" className="subtitulo">
          Equivalencias con otros planes
        </h2>
        {puedeAdministrar && !sinPlan && (
          <button
            type="button"
            className="boton boton--secundario"
            onClick={() => setRegistrando(true)}
          >
            Registrar equivalencia
          </button>
        )}
      </div>
      <p className="nota">
        Materias de esta versión y su equivalente directa en otro plan de la carrera, con la
        resolución que la respalda. Sirven para la migración progresiva entre planes; el sistema no
        las aplica a estudiantes.
        {sinPlan && ' Esta versión no indica su código de plan, por eso no admite equivalencias.'}
      </p>
      <MensajeError error={error} />
      <TablaDatos
        titulo="Equivalencias"
        total={lista?.length}
        filas={lista}
        error={Boolean(error)}
        clave={(e) => e.id}
        vacio={
          <EstadoVacio titulo="Sin equivalencias registradas" icono="materia">
            {puedeAdministrar &&
              !sinPlan &&
              'Use «Registrar equivalencia» para agregar la primera.'}
          </EstadoVacio>
        }
        columnas={[
          { titulo: 'Materia', celda: (e) => <MateriaCelda materia={e.origen} /> },
          { titulo: 'Equivale a', celda: (e) => <MateriaCelda materia={e.destino} /> },
          {
            titulo: 'Resolución',
            celda: (e) => (
              <>
                <span className="celda-principal">{e.resolucion}</span>
                {e.observacion && <span className="celda-secundaria">{e.observacion}</span>}
              </>
            ),
          },
          {
            titulo: 'Estado',
            celda: (e) =>
              e.anulacion ? (
                <>
                  <Etiqueta tono="neutra">Anulada</Etiqueta>
                  <span className="celda-secundaria">{e.anulacion.motivo}</span>
                </>
              ) : (
                <>
                  <Etiqueta tono="exito">Registrada</Etiqueta>
                  <span className="celda-secundaria">
                    {e.registradoPor.nombreCompleto} · {fechaHora(e.registradoEn)}
                  </span>
                </>
              ),
          },
          ...(puedeAdministrar
            ? [
                {
                  titulo: 'Acciones',
                  celda: (e: Equivalencia) =>
                    !e.anulacion && (
                      <button
                        type="button"
                        className="boton boton--secundario boton--pequeno"
                        onClick={() => setAnulando(e)}
                      >
                        Anular
                        <span className="solo-lector">
                          {' '}
                          {e.origen.sigla} → {e.destino.sigla}
                        </span>
                      </button>
                    ),
                },
              ]
            : []),
        ]}
      />
      {registrando && (
        <FormularioEquivalencia
          detalle={detalle}
          onCerrar={() => setRegistrando(false)}
          onRegistrada={(e) => {
            reemplazar(e);
            setRegistrando(false);
            notificar(`Equivalencia ${e.origen.sigla} → ${e.destino.sigla} registrada.`);
          }}
          onSesionTerminada={onSesionTerminada}
        />
      )}
      {anulando && (
        <FormularioAnulacion
          equivalencia={anulando}
          onCerrar={() => setAnulando(undefined)}
          onAnulada={(e) => {
            reemplazar(e);
            setAnulando(undefined);
            notificar('Equivalencia anulada; se conserva en el historial.');
          }}
          onSesionTerminada={onSesionTerminada}
        />
      )}
    </section>
  );
}

function MateriaCelda({ materia }: Readonly<{ materia: MateriaDePlan }>) {
  return (
    <>
      <span className="celda-principal">
        {materia.sigla} · {materia.nombre}
      </span>
      <span className="celda-secundaria">
        Plan {materia.planCodigo} · versión {materia.versionNumero}
      </span>
    </>
  );
}

function FormularioEquivalencia({
  detalle,
  onCerrar,
  onRegistrada,
  onSesionTerminada,
}: Readonly<{
  detalle: DetalleMalla;
  onCerrar: () => void;
  onRegistrada: (e: Equivalencia) => void;
  onSesionTerminada: (error: ErrorApi) => void;
}>) {
  const v = detalle.version;
  const [otras, setOtras] = useState<ResumenMalla[]>();
  const [otra, setOtra] = useState<{ id: number; materias: MateriaMalla[] }>();
  const [materiaOrigen, setMateriaOrigen] = useState('');
  const [versionDestino, setVersionDestino] = useState('');
  const [materiaDestino, setMateriaDestino] = useState('');
  const [resolucion, setResolucion] = useState('');
  const [observacion, setObservacion] = useState('');
  const [enviando, setEnviando] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);

  // Versiones de otros planes de la misma carrera.
  useEffect(() => {
    let vigente = true;
    todasLasPaginas((pagina, tamano) => listarMallas(v.carreraCodigo, pagina, tamano))
      .then(
        (todas) =>
          vigente &&
          setOtras(todas.filter((o) => o.planCodigo !== null && o.planCodigo !== v.planCodigo)),
      )
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [v.carreraCodigo, v.planCodigo, manejar]);

  // Materias de la versión elegida del otro plan.
  useEffect(() => {
    if (!versionDestino) return;
    let vigente = true;
    const id = Number(versionDestino);
    obtenerMalla(id)
      .then((d) => vigente && setOtra({ id, materias: d.materias }))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [versionDestino, manejar]);

  const materiasDestino = otra?.id === Number(versionDestino) ? otra.materias : undefined;

  async function enviar() {
    setEnviando(true);
    setError(undefined);
    try {
      onRegistrada(
        await registrarEquivalencia({
          materiaOrigenId: Number(materiaOrigen),
          materiaDestinoId: Number(materiaDestino),
          resolucion: resolucion.trim(),
          observacion: observacion.trim() || null,
        }),
      );
    } catch (err) {
      manejar(err);
      setEnviando(false);
    }
  }

  return (
    <CajonFormulario
      titulo="Registrar equivalencia"
      subtitulo={`Materia del plan ${v.planCodigo ?? ''} (versión ${v.numero}) y su equivalente directa en otro plan de la carrera.`}
      sucio={[materiaOrigen, versionDestino, materiaDestino, resolucion, observacion].some(
        (x) => x !== '',
      )}
      ocupado={enviando}
      error={error}
      textoEnviar="Registrar equivalencia"
      onEnviar={() => void enviar()}
      onCerrar={onCerrar}
    >
      <Campo id="equivalencia-origen" etiqueta={`Materia del plan ${v.planCodigo ?? ''}`}>
        <select
          id="equivalencia-origen"
          required
          value={materiaOrigen}
          onChange={(e) => setMateriaOrigen(e.target.value)}
        >
          <option value="">Elija una materia</option>
          {detalle.materias.map((m) => (
            <option key={m.id} value={m.id}>
              {m.sigla} · {m.nombre}
            </option>
          ))}
        </select>
      </Campo>
      <Campo
        id="equivalencia-version"
        etiqueta="Otro plan"
        ayuda={
          otras?.length === 0
            ? 'No hay versiones de otro plan de esta carrera. Registre primero la malla del otro plan.'
            : undefined
        }
      >
        <select
          id="equivalencia-version"
          required
          disabled={!otras || otras.length === 0}
          value={versionDestino}
          onChange={(e) => {
            setVersionDestino(e.target.value);
            setMateriaDestino('');
          }}
        >
          <option value="">{otras ? 'Elija un plan y versión' : 'Cargando…'}</option>
          {otras?.map((o) => (
            <option key={o.id} value={o.id}>
              Plan {o.planCodigo} · versión {o.numero}
              {o.vigente ? ' (vigente)' : ''}
            </option>
          ))}
        </select>
      </Campo>
      <Campo id="equivalencia-destino" etiqueta="Materia equivalente">
        <select
          id="equivalencia-destino"
          required
          disabled={!materiasDestino}
          value={materiaDestino}
          onChange={(e) => setMateriaDestino(e.target.value)}
        >
          <option value="">
            {versionDestino && !materiasDestino ? 'Cargando…' : 'Elija una materia'}
          </option>
          {materiasDestino?.map((m) => (
            <option key={m.id} value={m.id}>
              {m.sigla} · {m.nombre}
            </option>
          ))}
        </select>
      </Campo>
      <Campo id="equivalencia-resolucion" etiqueta="Resolución que la respalda">
        <input
          id="equivalencia-resolucion"
          required
          maxLength={200}
          value={resolucion}
          onChange={(e) => setResolucion(e.target.value)}
        />
      </Campo>
      <Campo id="equivalencia-observacion" etiqueta="Observación" opcional>
        <textarea
          id="equivalencia-observacion"
          rows={2}
          maxLength={500}
          value={observacion}
          onChange={(e) => setObservacion(e.target.value)}
        />
      </Campo>
    </CajonFormulario>
  );
}

function FormularioAnulacion({
  equivalencia,
  onCerrar,
  onAnulada,
  onSesionTerminada,
}: Readonly<{
  equivalencia: Equivalencia;
  onCerrar: () => void;
  onAnulada: (e: Equivalencia) => void;
  onSesionTerminada: (error: ErrorApi) => void;
}>) {
  const [motivo, setMotivo] = useState('');
  const [enviando, setEnviando] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);

  async function enviar() {
    setEnviando(true);
    setError(undefined);
    try {
      onAnulada(await anularEquivalencia(equivalencia.id, motivo.trim()));
    } catch (err) {
      manejar(err);
      setEnviando(false);
    }
  }

  return (
    <CajonFormulario
      titulo="Anular equivalencia"
      subtitulo={`${equivalencia.origen.sigla} → ${equivalencia.destino.sigla}. La equivalencia anulada se conserva con el motivo.`}
      sucio={motivo !== ''}
      ocupado={enviando}
      error={error}
      peligro
      textoEnviar="Anular equivalencia"
      onEnviar={() => void enviar()}
      onCerrar={onCerrar}
    >
      <Campo id="anulacion-motivo" etiqueta="Motivo">
        <textarea
          id="anulacion-motivo"
          required
          rows={3}
          maxLength={500}
          value={motivo}
          onChange={(e) => setMotivo(e.target.value)}
        />
      </Campo>
    </CajonFormulario>
  );
}
