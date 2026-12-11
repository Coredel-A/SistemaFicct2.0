import { useEffect, useState, type FormEvent } from 'react';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  limiteMaterias,
  registrarSolicitud,
  tiposTramite,
  type DetalleSolicitud,
  type TipoTramite,
  type ValorLimite,
} from '../../api/solicitudes.ts';
import MensajeError from '../MensajeError.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';

interface Props {
  onGuardado: (detalle: DetalleSolicitud) => void;
  onCancelar: () => void;
  onSesionTerminada: (error: ErrorApi) => void;
}

interface Materia {
  materia: string;
  grupo: string;
}

/**
 * Alta de una solicitud recibida (CU-09). En casos especiales se registran PPA y materias: el PPA
 * es solo referencia y superar el límite provisional de materias es una advertencia, no un
 * rechazo.
 */
export default function FormularioSolicitud({
  onGuardado,
  onCancelar,
  onSesionTerminada,
}: Readonly<Props>) {
  const [tipos, setTipos] = useState<TipoTramite[]>([]);
  const [limite, setLimite] = useState<ValorLimite | null>(null);
  const [datos, setDatos] = useState({
    tipoTramite: '',
    estudianteNombre: '',
    estudianteRegistro: '',
    periodo: '',
    fechaRecepcion: '',
    descripcion: '',
    ppa: '',
  });
  const [materias, setMaterias] = useState<Materia[]>([{ materia: '', grupo: '' }]);
  const [guardando, setGuardando] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);

  useEffect(() => {
    tiposTramite().then(setTipos).catch(manejar);
    limiteMaterias()
      .then((l) => setLimite(l.vigente))
      .catch(manejar);
  }, [manejar]);

  const tipo = tipos.find((t) => t.codigo === datos.tipoTramite);
  const esCaso = tipo?.casoEspecial ?? false;
  const materiasLlenas = materias.filter((m) => m.materia.trim() !== '');
  const supera = esCaso && limite !== null && materiasLlenas.length > limite.valor;

  const campo = (clave: keyof typeof datos) => ({
    value: datos[clave],
    onChange: (e: { target: { value: string } }) => setDatos({ ...datos, [clave]: e.target.value }),
  });

  async function guardar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault();
    setError(undefined);
    setGuardando(true);
    try {
      onGuardado(
        await registrarSolicitud({
          tipoTramite: datos.tipoTramite,
          estudianteNombre: datos.estudianteNombre,
          estudianteRegistro: datos.estudianteRegistro,
          periodo: datos.periodo,
          fechaRecepcion: datos.fechaRecepcion,
          descripcion: datos.descripcion,
          ...(esCaso
            ? {
                ppa: datos.ppa === '' ? undefined : Number(datos.ppa),
                materias: materiasLlenas.map((m) => ({
                  materia: m.materia,
                  ...(m.grupo.trim() ? { grupo: m.grupo } : {}),
                })),
              }
            : {}),
        }),
      );
    } catch (e) {
      manejar(e);
    } finally {
      setGuardando(false);
    }
  }

  return (
    <section aria-labelledby="titulo-nueva-solicitud" className="seccion">
      <div className="seccion__encabezado">
        <h2 id="titulo-nueva-solicitud">Registrar solicitud recibida</h2>
        <p className="nota">
          La fecha de registro la asigna el sistema. Los requisitos aplicables se toman de la
          versión del catálogo vigente a la fecha de recepción, si existe.
        </p>
      </div>

      <form
        className="tarjeta formulario formulario--ancho"
        onSubmit={guardar}
        aria-label="Registrar solicitud recibida"
      >
        <div className="rejilla-campos">
          <div className="campo">
            <label htmlFor="sol-tipo">Tipo de trámite</label>
            <select id="sol-tipo" required {...campo('tipoTramite')}>
              <option value="">Seleccione…</option>
              {tipos.map((t) => (
                <option key={t.codigo} value={t.codigo} disabled={!t.habilitado}>
                  {t.nombre}
                  {t.habilitado ? '' : ' (no habilitado)'}
                </option>
              ))}
            </select>
            {tipo?.nota && <p className="campo__ayuda">{tipo.nota}</p>}
          </div>
          <div className="campo">
            <label htmlFor="sol-periodo">Periodo</label>
            <input id="sol-periodo" required maxLength={20} {...campo('periodo')} />
          </div>
          <div className="campo">
            <label htmlFor="sol-nombre">Nombre del estudiante</label>
            <input id="sol-nombre" required maxLength={300} {...campo('estudianteNombre')} />
          </div>
          <div className="campo">
            <label htmlFor="sol-registro">Registro universitario (opcional)</label>
            <input id="sol-registro" maxLength={30} {...campo('estudianteRegistro')} />
          </div>
          <div className="campo">
            <label htmlFor="sol-fecha">Fecha de recepción</label>
            <input id="sol-fecha" type="date" required {...campo('fechaRecepcion')} />
          </div>
          <div className="campo campo--completo">
            <label htmlFor="sol-descripcion">Lo solicitado (opcional)</label>
            <textarea id="sol-descripcion" maxLength={4000} rows={3} {...campo('descripcion')} />
          </div>
        </div>

        {esCaso && (
          <fieldset className="campo campo--grupo">
            <legend>Caso especial académico</legend>
            <div className="campo">
              <label htmlFor="sol-ppa">PPA (referencia, opcional)</label>
              <input id="sol-ppa" type="number" min={0} max={100} step="0.01" {...campo('ppa')} />
              <p className="campo__ayuda">
                El PPA solo apoya el análisis de las autoridades; no excluye ni prioriza la
                solicitud.
              </p>
            </div>
            {materias.map((m, i) => (
              <div className="opciones-en-linea" key={i}>
                <div className="campo">
                  <label htmlFor={`sol-materia-${i}`}>Materia {i + 1}</label>
                  <input
                    id={`sol-materia-${i}`}
                    maxLength={100}
                    value={m.materia}
                    onChange={(e) =>
                      setMaterias(
                        materias.map((x, j) => (j === i ? { ...x, materia: e.target.value } : x)),
                      )
                    }
                  />
                </div>
                <div className="campo">
                  <label htmlFor={`sol-grupo-${i}`}>Grupo {i + 1}</label>
                  <input
                    id={`sol-grupo-${i}`}
                    maxLength={20}
                    value={m.grupo}
                    onChange={(e) =>
                      setMaterias(
                        materias.map((x, j) => (j === i ? { ...x, grupo: e.target.value } : x)),
                      )
                    }
                  />
                </div>
              </div>
            ))}
            <button
              type="button"
              className="boton boton--secundario boton--pequeno"
              onClick={() => setMaterias([...materias, { materia: '', grupo: '' }])}
            >
              Agregar materia
            </button>
            {limite && (
              <p className="nota nota--pequena">
                Límite provisional vigente: {limite.valor} materias (configurable; sin normativa
                confirmada).
              </p>
            )}
            {supera && (
              <p role="status" className="mensaje mensaje--aviso">
                La solicitud supera el límite provisional de {limite?.valor} materias. Se registrará
                igualmente con esta advertencia para el análisis de las autoridades.
              </p>
            )}
          </fieldset>
        )}

        <MensajeError error={error} />
        <div className="formulario__acciones">
          <button type="submit" className="boton boton--primario" disabled={guardando}>
            {guardando ? 'Guardando…' : 'Registrar'}
          </button>
          <button type="button" className="boton boton--secundario" onClick={onCancelar}>
            Cancelar
          </button>
        </div>
      </form>
    </section>
  );
}
