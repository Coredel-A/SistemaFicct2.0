import { useRef, useState, type FormEvent } from 'react';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  leerPoa,
  registrarGestion,
  type ActividadLeida,
  type LecturaPoa,
  type PartidaLeida,
} from '../../api/poa.ts';
import { monto } from '../../formato.ts';
import CajonFormulario from '../CajonFormulario.tsx';
import { Campo, Etiqueta } from '../comunes.tsx';
import EncabezadoPagina, { type Miga } from '../EncabezadoPagina.tsx';
import MensajeError from '../MensajeError.tsx';
import { useAvisoCambios, useNavegacionModulo } from '../navegacion.tsx';
import TablaDatos from '../TablaDatos.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';
import VisorPdf from './VisorPdf.tsx';

type Con<T> = T & { clave: number };

const ACTIVIDAD_VACIA: ActividadLeida = {
  codigo: null,
  descripcion: '',
  indicador: null,
  meta: null,
  responsable: null,
  presupuesto: null,
};
const PARTIDA_VACIA: PartidaLeida = { codigo: null, descripcion: '', monto: null };

const centavos = (v: number | null) => Math.round((v ?? 0) * 100);

/**
 * Registro de un POA recibido (RF-22, CU-22): se eligen sus documentos, el sistema lee los datos y
 * el Director los comprueba junto al documento antes de registrar. También se puede completar a
 * mano.
 */
export default function RegistroPoa({
  migas,
  onSesionTerminada,
}: Readonly<{ migas: Miga[]; onSesionTerminada: (error: ErrorApi) => void }>) {
  const { ir } = useNavegacionModulo();
  const [firmado, setFirmado] = useState<File>();
  const [digital, setDigital] = useState<File>();
  const [verFirmado, setVerFirmado] = useState(false);
  const [lectura, setLectura] = useState<LecturaPoa>();
  const [anio, setAnio] = useState('');
  const [presupuesto, setPresupuesto] = useState('');
  const [observacion, setObservacion] = useState('');
  const [actividades, setActividades] = useState<Con<ActividadLeida>[]>([]);
  const [partidas, setPartidas] = useState<Con<PartidaLeida>[]>([]);
  const siguiente = useRef(1);
  const [editandoActividad, setEditandoActividad] = useState<Con<ActividadLeida>>();
  const [editandoPartida, setEditandoPartida] = useState<Con<PartidaLeida>>();
  const [ocupado, setOcupado] = useState<'leyendo' | 'registrando'>();
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);
  const { aviso, liberar } = useAvisoCambios(
    [anio, presupuesto, observacion].some((v) => v !== '') ||
      firmado !== undefined ||
      digital !== undefined ||
      actividades.length > 0 ||
      partidas.length > 0,
  );

  const total = presupuesto === '' ? null : Number(presupuesto);
  const asignado = actividades.reduce((s, a) => s + centavos(a.presupuesto), 0);
  const enPartidas = partidas.reduce((s, p) => s + centavos(p.monto), 0);
  const sinMonto = actividades.filter((a) => a.presupuesto === null).length;
  const visible = verFirmado ? (firmado ?? digital) : (digital ?? firmado);

  const faltantes = [
    !firmado && !digital && 'el documento del POA',
    anio === '' && 'el año de la gestión',
    total === null && 'el presupuesto total',
    actividades.length === 0 && 'al menos una actividad',
    sinMonto > 0 && `el presupuesto de ${sinMonto} actividades`,
  ].filter((f): f is string => Boolean(f));

  const numerar = <T,>(filas: T[]): Con<T>[] =>
    filas.map((f) => ({ ...f, clave: siguiente.current++ }));

  async function leer() {
    // El digital trae el texto exacto; el firmado suele ser un escaneo y se lee con OCR.
    const documento = digital ?? firmado;
    if (!documento) {
      setError({ mensaje: 'Elija el PDF del POA.', detalles: [] });
      return;
    }
    setOcupado('leyendo');
    setError(undefined);
    setLectura(undefined);
    try {
      const l = await leerPoa(documento);
      setLectura(l);
      if (l.anio !== null) setAnio(String(l.anio));
      if (l.presupuestoTotal !== null) setPresupuesto(String(l.presupuestoTotal));
      setActividades(numerar(l.actividades));
      setPartidas(numerar(l.partidas));
    } catch (e) {
      manejar(e);
    } finally {
      setOcupado(undefined);
    }
  }

  async function registrar(e: FormEvent) {
    e.preventDefault();
    if (faltantes.length > 0) {
      setError({ mensaje: `Falta ${faltantes.join(', ')}.`, detalles: [] });
      return;
    }
    setOcupado('registrando');
    setError(undefined);
    try {
      const g = await registrarGestion(
        {
          anio: Number(anio),
          presupuestoTotal: Number(presupuesto),
          observacion: observacion.trim() || null,
          actividades: actividades.map((a) => ({
            codigo: a.codigo,
            descripcion: a.descripcion,
            indicador: a.indicador,
            meta: a.meta,
            responsable: a.responsable,
            presupuestoAsignado: a.presupuesto ?? 0,
          })),
          partidas: partidas.map((p) => ({
            codigo: p.codigo,
            descripcion: p.descripcion,
            monto: p.monto ?? 0,
          })),
        },
        { firmado, digital },
      );
      liberar();
      ir(`/${g.gestion.id}`, { reemplazar: true });
    } catch (err) {
      manejar(err);
      setOcupado(undefined);
    }
  }

  const guardar = <T,>(filas: Con<T>[], fila: Con<T>) =>
    filas.some((f) => f.clave === fila.clave)
      ? filas.map((f) => (f.clave === fila.clave ? fila : f))
      : [...filas, fila];

  return (
    <div className="seccion">
      {aviso}
      <EncabezadoPagina
        titulo="Registrar POA"
        migas={migas}
        descripcion="Suba el POA que recibió. El sistema lee sus datos y usted los comprueba antes de registrarlo; después no se modifican."
      />

      <section className="tarjeta formulario" aria-labelledby="titulo-documentos">
        <h2 id="titulo-documentos" className="campo--completo">
          1. Documento
        </h2>
        <Campo
          id="poa-digital"
          etiqueta="POA digital (PDF)"
          ayuda="El archivo tal como se lo entregaron, antes de imprimirlo. Es el que mejor se lee."
        >
          <input
            id="poa-digital"
            type="file"
            accept=".pdf,application/pdf"
            aria-describedby="poa-digital-ayuda"
            onChange={(e) => {
              setDigital(e.target.files?.[0]);
              setLectura(undefined);
            }}
          />
        </Campo>
        <Campo
          id="poa-firmado"
          etiqueta="POA firmado (PDF escaneado)"
          ayuda="El documento con firmas y sellos. Puede subir uno solo ahora y agregar el otro después."
        >
          <input
            id="poa-firmado"
            type="file"
            accept=".pdf,application/pdf"
            aria-describedby="poa-firmado-ayuda"
            onChange={(e) => {
              setFirmado(e.target.files?.[0]);
              setLectura(undefined);
            }}
          />
        </Campo>
        <div className="formulario__acciones">
          <button
            type="button"
            className={`boton ${lectura ? 'boton--secundario' : 'boton--primario'}`}
            disabled={ocupado !== undefined || (!firmado && !digital)}
            onClick={() => void leer()}
          >
            {ocupado === 'leyendo' && <span className="indicador-carga" aria-hidden="true" />}
            {ocupado === 'leyendo' && 'Leyendo el documento…'}
            {ocupado !== 'leyendo' && (lectura ? 'Leer de nuevo' : 'Leer los datos del documento')}
          </button>
          {!lectura && ocupado !== 'leyendo' && (
            <span className="nota">También puede completar los datos a mano, más abajo.</span>
          )}
        </div>
        {lectura && (
          <div className="poa-lectura campo--completo" role="status">
            <p>
              <strong>
                Se leyeron {lectura.actividades.length} actividades
                {lectura.partidas.length > 0 && ` y ${lectura.partidas.length} partidas`}.
              </strong>{' '}
              {lectura.digital
                ? 'Compruebe que coincidan con el documento.'
                : 'Es un escaneo leído con OCR: compruebe cada monto, puede haber errores.'}
            </p>
            {lectura.avisos.length > 0 && (
              <ul>
                {lectura.avisos.map((a) => (
                  <li key={a}>{a}</li>
                ))}
              </ul>
            )}
          </div>
        )}
      </section>

      <MensajeError error={error} />

      <div className={visible ? 'poa-comprobar' : undefined}>
        <form className="poa-comprobar__datos" onSubmit={registrar} aria-label="Registrar POA">
          <section className="tarjeta formulario" aria-labelledby="titulo-datos">
            <h2 id="titulo-datos" className="campo--completo">
              2. Datos del POA
            </h2>
            <Campo id="poa-anio" etiqueta="Gestión (año)">
              <input
                id="poa-anio"
                type="number"
                required
                min={2000}
                max={2100}
                value={anio}
                onChange={(e) => setAnio(e.target.value)}
              />
            </Campo>
            <Campo id="poa-presupuesto" etiqueta="Presupuesto total (Bs)">
              <input
                id="poa-presupuesto"
                type="number"
                required
                min={0}
                step="0.01"
                value={presupuesto}
                onChange={(e) => setPresupuesto(e.target.value)}
              />
            </Campo>
            <Campo id="poa-observacion" etiqueta="Observación" opcional completo>
              <textarea
                id="poa-observacion"
                rows={2}
                maxLength={1000}
                value={observacion}
                onChange={(e) => setObservacion(e.target.value)}
              />
            </Campo>
          </section>

          <TablaDatos
            titulo="Actividades"
            total={actividades.length}
            filas={actividades}
            clave={(a) => a.clave}
            vacio="Lea el documento o agregue las actividades a mano."
            columnas={[
              {
                titulo: 'Actividad',
                celda: (a) => (
                  <>
                    <span className="celda-principal">
                      {a.codigo && `${a.codigo} · `}
                      {a.descripcion}
                    </span>
                    <span className="celda-secundaria">
                      {[a.meta && `Meta: ${a.meta}`, a.responsable].filter(Boolean).join(' · ') ||
                        'Sin meta'}
                    </span>
                  </>
                ),
              },
              {
                titulo: 'Presupuesto',
                clase: 'tabla__numero',
                celda: (a) =>
                  a.presupuesto === null ? (
                    <Etiqueta tono="aviso">Falta</Etiqueta>
                  ) : (
                    monto(a.presupuesto)
                  ),
              },
              {
                titulo: <span className="solo-lector">Acciones</span>,
                clase: 'tabla__acciones',
                celda: (a) => (
                  <Acciones
                    nombre={a.descripcion}
                    onEditar={() => setEditandoActividad(a)}
                    onQuitar={() => setActividades((f) => f.filter((x) => x.clave !== a.clave))}
                  />
                ),
              },
            ]}
            pie={
              <PieTabla
                texto="Agregar actividad"
                suma={asignado}
                total={total}
                hay={actividades.length > 0}
                onAgregar={() =>
                  setEditandoActividad({ ...ACTIVIDAD_VACIA, clave: siguiente.current++ })
                }
              />
            }
          />

          <TablaDatos
            titulo="Partidas de gasto (opcional)"
            total={partidas.length}
            filas={partidas}
            clave={(p) => p.clave}
            vacio="Si el POA trae el presupuesto por partida, agréguelo para ver en qué se gasta."
            columnas={[
              {
                titulo: 'Partida',
                celda: (p) => (p.codigo ? `${p.codigo} · ${p.descripcion}` : p.descripcion),
              },
              { titulo: 'Monto', clase: 'tabla__numero', celda: (p) => monto(p.monto) },
              {
                titulo: <span className="solo-lector">Acciones</span>,
                clase: 'tabla__acciones',
                celda: (p) => (
                  <Acciones
                    nombre={p.descripcion}
                    onEditar={() => setEditandoPartida(p)}
                    onQuitar={() => setPartidas((f) => f.filter((x) => x.clave !== p.clave))}
                  />
                ),
              },
            ]}
            pie={
              <PieTabla
                texto="Agregar partida"
                suma={enPartidas}
                total={total}
                hay={partidas.length > 0}
                onAgregar={() =>
                  setEditandoPartida({ ...PARTIDA_VACIA, clave: siguiente.current++ })
                }
              />
            }
          />

          <div className="tarjeta poa-registrar">
            <p className="nota">
              {faltantes.length > 0
                ? `Falta ${faltantes.join(', ')}.`
                : 'Al registrar, confirma que los datos coinciden con el documento.'}
            </p>
            <div className="formulario__acciones">
              <button
                type="submit"
                className="boton boton--primario"
                disabled={ocupado !== undefined}
              >
                {ocupado === 'registrando' ? 'Registrando…' : 'Registrar POA'}
              </button>
              <button type="button" className="boton boton--secundario" onClick={() => ir('')}>
                Cancelar
              </button>
            </div>
          </div>
        </form>

        {visible && (
          <aside className="poa-comprobar__visor tarjeta" aria-label="Documento para comparar">
            <div className="tarjeta__cabecera">
              <h2>Documento</h2>
              {firmado && digital && (
                <button
                  type="button"
                  className="boton boton--secundario boton--pequeno"
                  onClick={() => setVerFirmado((v) => !v)}
                >
                  {verFirmado ? 'Ver el digital' : 'Ver el firmado'}
                </button>
              )}
            </div>
            <VisorPdf fuente={visible} titulo={`Documento: ${visible.name}`} />
          </aside>
        )}
      </div>

      {editandoActividad && (
        <CajonActividad
          key={editandoActividad.clave}
          inicial={editandoActividad}
          nueva={!actividades.some((a) => a.clave === editandoActividad.clave)}
          onCerrar={() => setEditandoActividad(undefined)}
          onGuardar={(a) => {
            setActividades((f) => guardar(f, a));
            setEditandoActividad(undefined);
          }}
        />
      )}
      {editandoPartida && (
        <CajonPartida
          key={editandoPartida.clave}
          inicial={editandoPartida}
          nueva={!partidas.some((p) => p.clave === editandoPartida.clave)}
          onCerrar={() => setEditandoPartida(undefined)}
          onGuardar={(p) => {
            setPartidas((f) => guardar(f, p));
            setEditandoPartida(undefined);
          }}
        />
      )}
    </div>
  );
}

function Acciones({
  nombre,
  onEditar,
  onQuitar,
}: Readonly<{ nombre: string; onEditar: () => void; onQuitar: () => void }>) {
  return (
    <>
      <button
        type="button"
        className="boton boton--secundario boton--pequeno"
        onClick={onEditar}
        aria-label={`Editar ${nombre}`}
      >
        Editar
      </button>
      <button
        type="button"
        className="boton boton--secundario boton--pequeno"
        onClick={onQuitar}
        aria-label={`Quitar ${nombre}`}
      >
        Quitar
      </button>
    </>
  );
}

/** Suma de las filas frente al total del documento: una diferencia suele ser un error de lectura. */
function PieTabla({
  texto,
  suma,
  total,
  hay,
  onAgregar,
}: Readonly<{
  texto: string;
  suma: number;
  total: number | null;
  hay: boolean;
  onAgregar: () => void;
}>) {
  const diferencia = total === null ? 0 : suma - centavos(total);
  return (
    <div className="poa-pie">
      <button type="button" className="boton boton--secundario boton--pequeno" onClick={onAgregar}>
        {texto}
      </button>
      {hay && (
        <p role="status" className={diferencia === 0 ? 'nota' : 'nota poa-pie__diferencia'}>
          Suma: {monto(suma / 100)}
          {total !== null &&
            (diferencia === 0
              ? ', igual al presupuesto total.'
              : `. ${diferencia > 0 ? 'Supera' : 'Faltan'} ${monto(Math.abs(diferencia) / 100)} ${diferencia > 0 ? 'al' : 'para el'} presupuesto total; compruebe los montos.`)}
        </p>
      )}
    </div>
  );
}

const limpio = (v: string) => v.trim() || null;

function CajonActividad({
  inicial,
  nueva,
  onGuardar,
  onCerrar,
}: Readonly<{
  inicial: Con<ActividadLeida>;
  nueva: boolean;
  onGuardar: (a: Con<ActividadLeida>) => void;
  onCerrar: () => void;
}>) {
  const [codigo, setCodigo] = useState(inicial.codigo ?? '');
  const [descripcion, setDescripcion] = useState(inicial.descripcion);
  const [indicador, setIndicador] = useState(inicial.indicador ?? '');
  const [meta, setMeta] = useState(inicial.meta ?? '');
  const [responsable, setResponsable] = useState(inicial.responsable ?? '');
  const [valor, setValor] = useState(inicial.presupuesto?.toString() ?? '');
  const sucio =
    codigo !== (inicial.codigo ?? '') ||
    descripcion !== inicial.descripcion ||
    indicador !== (inicial.indicador ?? '') ||
    meta !== (inicial.meta ?? '') ||
    responsable !== (inicial.responsable ?? '') ||
    valor !== (inicial.presupuesto?.toString() ?? '');
  return (
    <CajonFormulario
      titulo={nueva ? 'Agregar actividad' : 'Editar actividad'}
      sucio={sucio}
      ocupado={false}
      textoEnviar={nueva ? 'Agregar' : 'Guardar cambios'}
      onCerrar={onCerrar}
      onEnviar={() =>
        onGuardar({
          clave: inicial.clave,
          codigo: limpio(codigo),
          descripcion: descripcion.trim(),
          indicador: limpio(indicador),
          meta: limpio(meta),
          responsable: limpio(responsable),
          presupuesto: Number(valor),
        })
      }
    >
      <Campo id="act-descripcion" etiqueta="Actividad" completo>
        <textarea
          id="act-descripcion"
          required
          rows={2}
          maxLength={500}
          value={descripcion}
          onChange={(e) => setDescripcion(e.target.value)}
        />
      </Campo>
      <Campo id="act-presupuesto" etiqueta="Presupuesto asignado (Bs)">
        <input
          id="act-presupuesto"
          type="number"
          required
          min={0}
          step="0.01"
          value={valor}
          onChange={(e) => setValor(e.target.value)}
        />
      </Campo>
      <Campo id="act-codigo" etiqueta="Código" opcional>
        <input
          id="act-codigo"
          maxLength={30}
          value={codigo}
          onChange={(e) => setCodigo(e.target.value)}
        />
      </Campo>
      <Campo id="act-meta" etiqueta="Meta" opcional completo>
        <input
          id="act-meta"
          maxLength={500}
          value={meta}
          onChange={(e) => setMeta(e.target.value)}
        />
      </Campo>
      <Campo id="act-indicador" etiqueta="Indicador" opcional completo>
        <input
          id="act-indicador"
          maxLength={500}
          value={indicador}
          onChange={(e) => setIndicador(e.target.value)}
        />
      </Campo>
      <Campo id="act-responsable" etiqueta="Unidad o cargo responsable" opcional completo>
        <input
          id="act-responsable"
          maxLength={200}
          value={responsable}
          onChange={(e) => setResponsable(e.target.value)}
        />
      </Campo>
    </CajonFormulario>
  );
}

function CajonPartida({
  inicial,
  nueva,
  onGuardar,
  onCerrar,
}: Readonly<{
  inicial: Con<PartidaLeida>;
  nueva: boolean;
  onGuardar: (p: Con<PartidaLeida>) => void;
  onCerrar: () => void;
}>) {
  const [codigo, setCodigo] = useState(inicial.codigo ?? '');
  const [descripcion, setDescripcion] = useState(inicial.descripcion);
  const [valor, setValor] = useState(inicial.monto?.toString() ?? '');
  return (
    <CajonFormulario
      titulo={nueva ? 'Agregar partida' : 'Editar partida'}
      sucio={
        codigo !== (inicial.codigo ?? '') ||
        descripcion !== inicial.descripcion ||
        valor !== (inicial.monto?.toString() ?? '')
      }
      ocupado={false}
      textoEnviar={nueva ? 'Agregar' : 'Guardar cambios'}
      onCerrar={onCerrar}
      onEnviar={() =>
        onGuardar({
          clave: inicial.clave,
          codigo: limpio(codigo),
          descripcion: descripcion.trim(),
          monto: Number(valor),
        })
      }
    >
      <Campo id="partida-codigo" etiqueta="Código" opcional>
        <input
          id="partida-codigo"
          maxLength={30}
          value={codigo}
          onChange={(e) => setCodigo(e.target.value)}
        />
      </Campo>
      <Campo id="partida-monto" etiqueta="Monto (Bs)">
        <input
          id="partida-monto"
          type="number"
          required
          min={0}
          step="0.01"
          value={valor}
          onChange={(e) => setValor(e.target.value)}
        />
      </Campo>
      <Campo id="partida-descripcion" etiqueta="Descripción" completo>
        <input
          id="partida-descripcion"
          required
          maxLength={300}
          value={descripcion}
          onChange={(e) => setDescripcion(e.target.value)}
        />
      </Campo>
    </CajonFormulario>
  );
}
