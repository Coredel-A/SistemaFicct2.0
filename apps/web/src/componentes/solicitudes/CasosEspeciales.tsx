import { useEffect, useState, type FormEvent } from 'react';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  cambiarLimiteMaterias,
  compararCasos,
  cuposPeriodo,
  limiteMaterias,
  registrarCupo,
  type Comparacion,
  type CuposPeriodo,
  type LimiteMaterias,
  type OrdenComparacion,
} from '../../api/solicitudes.ts';
import { fecha, fechaHora } from '../../formato.ts';
import MensajeError from '../MensajeError.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';

interface Props {
  puedeComparar: boolean;
  puedeConfigurarLimite: boolean;
  puedeRegistrarCupos: boolean;
  onAbrir: (id: number) => void;
  onSesionTerminada: (error: ErrorApi) => void;
}

const ORDENES: { valor: OrdenComparacion; etiqueta: string }[] = [
  { valor: 'PPA_DESCENDENTE', etiqueta: 'PPA de mayor a menor' },
  { valor: 'PPA_ASCENDENTE', etiqueta: 'PPA de menor a mayor' },
  { valor: 'FECHA_RECEPCION', etiqueta: 'Fecha de recepción' },
];

/**
 * Casos especiales académicos (CU-14, CU-15, CU-16): límite provisional de materias con historial,
 * cupos de referencia y comparación por PPA. La comparación es apoyo para las autoridades: no
 * admite, rechaza ni prioriza.
 */
export default function CasosEspeciales({
  puedeComparar,
  puedeConfigurarLimite,
  puedeRegistrarCupos,
  onAbrir,
  onSesionTerminada,
}: Readonly<Props>) {
  const [periodo, setPeriodo] = useState('');
  const [orden, setOrden] = useState<OrdenComparacion>('PPA_DESCENDENTE');
  const [comparacion, setComparacion] = useState<Comparacion>();
  const [cupos, setCupos] = useState<CuposPeriodo>();
  const [limite, setLimite] = useState<LimiteMaterias>();
  const [confirmacion, setConfirmacion] = useState<string>();
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);

  useEffect(() => {
    limiteMaterias().then(setLimite).catch(manejar);
  }, [manejar]);

  async function consultar(evento?: FormEvent<HTMLFormElement>, criterio = orden) {
    evento?.preventDefault();
    setError(undefined);
    setConfirmacion(undefined);
    try {
      setCupos(await cuposPeriodo(periodo));
      setComparacion(puedeComparar ? await compararCasos(periodo, criterio) : undefined);
    } catch (e) {
      manejar(e);
    }
  }

  return (
    <section className="seccion" aria-labelledby="titulo-casos">
      <div className="seccion__encabezado">
        <h2 id="titulo-casos">Casos especiales académicos</h2>
        <p className="nota">
          Se reciben todas las solicitudes del periodo. El PPA es una referencia: el sistema no
          aplica umbrales, no selecciona y no rechaza. La decisión la toman las autoridades.
        </p>
      </div>
      {confirmacion && (
        <p role="status" className="mensaje mensaje--exito">
          {confirmacion}
        </p>
      )}
      <MensajeError error={error} />

      <form
        className="tarjeta filtros"
        onSubmit={(e) => consultar(e)}
        aria-label="Consultar periodo"
      >
        <div className="campo">
          <label htmlFor="casos-periodo">Periodo</label>
          <input
            id="casos-periodo"
            required
            maxLength={20}
            value={periodo}
            onChange={(e) => setPeriodo(e.target.value)}
          />
        </div>
        {puedeComparar && (
          <div className="campo">
            <label htmlFor="casos-orden">Ordenar por</label>
            <select
              id="casos-orden"
              value={orden}
              onChange={(e) => {
                const valor = e.target.value as OrdenComparacion;
                setOrden(valor);
                if (comparacion) void consultar(undefined, valor);
              }}
            >
              {ORDENES.map((o) => (
                <option key={o.valor} value={o.valor}>
                  {o.etiqueta}
                </option>
              ))}
            </select>
          </div>
        )}
        <div className="filtros__acciones">
          <button type="submit" className="boton boton--primario">
            Consultar
          </button>
        </div>
      </form>

      {comparacion && (
        <div className="tarjeta tarjeta--tabla">
          <p className="mensaje mensaje--info">{comparacion.aviso}</p>
          <section className="tabla-desplazable" aria-labelledby="titulo-comparacion" tabIndex={0}>
            <table>
              <caption id="titulo-comparacion">
                Solicitudes del periodo {comparacion.periodo} ({comparacion.totalSolicitudes};{' '}
                {comparacion.solicitudesSinPpa} sin PPA registrado)
              </caption>
              <thead>
                <tr>
                  <th scope="col">Fila</th>
                  <th scope="col">Estudiante</th>
                  <th scope="col">PPA (referencia)</th>
                  <th scope="col">Materias</th>
                  <th scope="col">Recepción</th>
                  <th scope="col">
                    <span className="solo-lector">Abrir</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {comparacion.solicitudes.length === 0 && (
                  <tr>
                    <td colSpan={6} className="tabla__vacia">
                      No hay solicitudes de casos especiales en este periodo.
                    </td>
                  </tr>
                )}
                {comparacion.solicitudes.map((f) => (
                  <tr key={f.solicitudId}>
                    <td data-etiqueta="Fila">{f.posicion}</td>
                    <td data-etiqueta="Estudiante">
                      <span className="celda-principal">{f.estudianteNombre}</span>
                      {f.estudianteRegistro && (
                        <span className="celda-secundaria">{f.estudianteRegistro}</span>
                      )}
                    </td>
                    <td data-etiqueta="PPA">
                      {f.ppa ?? 'Sin PPA'}
                      {f.empatePpa && <span className="etiqueta etiqueta--neutra">Empate</span>}
                    </td>
                    <td data-etiqueta="Materias">
                      {f.materias
                        .map((m) => m.materia + (m.grupo ? ` (${m.grupo})` : ''))
                        .join(', ') || '—'}
                      {f.limiteMaterias?.supera && (
                        <span className="etiqueta etiqueta--alerta">
                          Supera el límite de {f.limiteMaterias.valor}
                        </span>
                      )}
                    </td>
                    <td data-etiqueta="Recepción">{fecha(f.fechaRecepcion)}</td>
                    <td className="tabla__acciones">
                      <button
                        type="button"
                        className="boton boton--secundario boton--pequeno"
                        onClick={() => onAbrir(f.solicitudId)}
                      >
                        Ver <span className="solo-lector">solicitud {f.solicitudId}</span>
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </section>
          <p className="nota nota--pequena">
            El número de fila solo indica la posición en el orden elegido; el orden entre
            solicitudes empatadas no es un criterio.
          </p>

          <section
            className="tabla-desplazable"
            aria-labelledby="titulo-materias-cupos"
            tabIndex={0}
          >
            <table>
              <caption id="titulo-materias-cupos">Materias y cupos de referencia</caption>
              <thead>
                <tr>
                  <th scope="col">Materia</th>
                  <th scope="col">Grupo</th>
                  <th scope="col">Solicitudes</th>
                  <th scope="col">Cupos disponibles</th>
                  <th scope="col">Origen del dato</th>
                </tr>
              </thead>
              <tbody>
                {comparacion.materias.map((m) => (
                  <tr key={`${m.materia}|${m.grupo ?? ''}`}>
                    <td>{m.materia}</td>
                    <td>{m.grupo ?? '—'}</td>
                    <td>{m.solicitudes}</td>
                    <td>{m.cuposDisponibles ?? 'Sin dato registrado'}</td>
                    <td>{m.origenCupos ?? '—'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </section>
        </div>
      )}

      {!puedeComparar && (
        <p className="nota">
          La comparación por PPA está disponible para Dirección y Coordinación (revisión de casos).
        </p>
      )}

      <div className="detalle__rejilla">
        <section className="tarjeta" aria-labelledby="titulo-limite">
          <h3 id="titulo-limite">Límite provisional de materias</h3>
          <p className="nota nota--pequena">
            Solo para casos especiales académicos. Sin normativa confirmada (DEC-F-003); superar el
            límite es una advertencia, no un rechazo.
          </p>
          {limite?.vigente && (
            <p>
              Vigente: <strong>{limite.vigente.valor}</strong> materias desde{' '}
              {fecha(limite.vigente.vigenteDesde)}
            </p>
          )}
          <h4 className="subtitulo">Historial</h4>
          <ul>
            {limite?.historial.map((v) => (
              <li key={v.id}>
                {v.valor} desde {fecha(v.vigenteDesde)} · {v.motivo} ·{' '}
                {v.registradoPor ? v.registradoPor.nombreCompleto : 'Valor inicial'} ·{' '}
                {fechaHora(v.registradoEn)}
              </li>
            ))}
          </ul>
          {puedeConfigurarLimite && (
            <FormularioLimite
              onGuardar={async (datos) => {
                setError(undefined);
                try {
                  setLimite(await cambiarLimiteMaterias(datos));
                  setConfirmacion('Límite actualizado; el valor anterior se conserva.');
                  return true;
                } catch (e) {
                  manejar(e);
                  return false;
                }
              }}
            />
          )}
        </section>

        <section className="tarjeta" aria-labelledby="titulo-cupos">
          <h3 id="titulo-cupos">Cupos de referencia</h3>
          {!cupos && <p className="nota">Consulte un periodo para ver sus cupos registrados.</p>}
          {cupos && cupos.vigentes.length === 0 && (
            <p className="nota">No hay cupos registrados para {cupos.periodo}.</p>
          )}
          {cupos && cupos.vigentes.length > 0 && (
            <ul>
              {cupos.vigentes.map((c) => (
                <li key={c.id}>
                  {c.materia}
                  {c.grupo ? ` (${c.grupo})` : ''}: {c.cuposDisponibles} · origen: {c.origen} ·{' '}
                  {c.registradoPor.nombreCompleto}
                </li>
              ))}
            </ul>
          )}
          {puedeRegistrarCupos && (
            <FormularioCupo
              periodo={periodo}
              onGuardar={async (datos) => {
                setError(undefined);
                try {
                  setCupos(await registrarCupo(datos));
                  setConfirmacion('Cupo de referencia registrado; los anteriores se conservan.');
                  return true;
                } catch (e) {
                  manejar(e);
                  return false;
                }
              }}
            />
          )}
        </section>
      </div>
    </section>
  );
}

function FormularioLimite({
  onGuardar,
}: Readonly<{
  onGuardar: (datos: {
    valor: number;
    vigenteDesde: string;
    motivo: string;
    fuente: string;
  }) => Promise<boolean>;
}>) {
  const [datos, setDatos] = useState({ valor: '', vigenteDesde: '', motivo: '', fuente: '' });
  return (
    <form
      className="formulario formulario--compacto"
      aria-label="Cambiar límite de materias"
      onSubmit={async (e: FormEvent<HTMLFormElement>) => {
        e.preventDefault();
        if (await onGuardar({ ...datos, valor: Number(datos.valor) })) {
          setDatos({ valor: '', vigenteDesde: '', motivo: '', fuente: '' });
        }
      }}
    >
      <div className="campo">
        <label htmlFor="lim-valor">Nuevo valor</label>
        <input
          id="lim-valor"
          type="number"
          min={1}
          max={100}
          required
          value={datos.valor}
          onChange={(e) => setDatos({ ...datos, valor: e.target.value })}
        />
      </div>
      <div className="campo">
        <label htmlFor="lim-vigencia">Vigente desde</label>
        <input
          id="lim-vigencia"
          type="date"
          required
          value={datos.vigenteDesde}
          onChange={(e) => setDatos({ ...datos, vigenteDesde: e.target.value })}
        />
      </div>
      <div className="campo">
        <label htmlFor="lim-motivo">Motivo</label>
        <input
          id="lim-motivo"
          required
          maxLength={1000}
          value={datos.motivo}
          onChange={(e) => setDatos({ ...datos, motivo: e.target.value })}
        />
      </div>
      <div className="campo">
        <label htmlFor="lim-fuente">Fuente o respaldo (opcional)</label>
        <input
          id="lim-fuente"
          maxLength={500}
          value={datos.fuente}
          onChange={(e) => setDatos({ ...datos, fuente: e.target.value })}
        />
      </div>
      <button type="submit" className="boton boton--secundario">
        Registrar cambio
      </button>
    </form>
  );
}

function FormularioCupo({
  periodo,
  onGuardar,
}: Readonly<{
  periodo: string;
  onGuardar: (datos: {
    periodo: string;
    materia: string;
    grupo: string;
    cuposDisponibles: number;
    origen: string;
    observacion: string;
  }) => Promise<boolean>;
}>) {
  const vacio = { materia: '', grupo: '', cuposDisponibles: '', origen: '', observacion: '' };
  const [datos, setDatos] = useState(vacio);
  return (
    <form
      className="formulario formulario--compacto"
      aria-label="Registrar cupo de referencia"
      onSubmit={async (e: FormEvent<HTMLFormElement>) => {
        e.preventDefault();
        if (
          await onGuardar({ ...datos, periodo, cuposDisponibles: Number(datos.cuposDisponibles) })
        ) {
          setDatos(vacio);
        }
      }}
    >
      <p className="nota nota--pequena">Periodo: {periodo || 'indique un periodo arriba'}</p>
      <div className="campo">
        <label htmlFor="cupo-materia">Materia</label>
        <input
          id="cupo-materia"
          required
          maxLength={100}
          value={datos.materia}
          onChange={(e) => setDatos({ ...datos, materia: e.target.value })}
        />
      </div>
      <div className="campo">
        <label htmlFor="cupo-grupo">Grupo (opcional)</label>
        <input
          id="cupo-grupo"
          maxLength={20}
          value={datos.grupo}
          onChange={(e) => setDatos({ ...datos, grupo: e.target.value })}
        />
      </div>
      <div className="campo">
        <label htmlFor="cupo-cantidad">Cupos disponibles</label>
        <input
          id="cupo-cantidad"
          type="number"
          min={0}
          required
          value={datos.cuposDisponibles}
          onChange={(e) => setDatos({ ...datos, cuposDisponibles: e.target.value })}
        />
      </div>
      <div className="campo">
        <label htmlFor="cupo-origen">Origen del dato</label>
        <input
          id="cupo-origen"
          required
          maxLength={500}
          value={datos.origen}
          onChange={(e) => setDatos({ ...datos, origen: e.target.value })}
        />
      </div>
      <button type="submit" className="boton boton--secundario" disabled={!periodo.trim()}>
        Registrar cupo
      </button>
    </form>
  );
}
