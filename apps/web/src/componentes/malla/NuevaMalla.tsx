import { useEffect, useState, type FormEvent } from 'react';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  crearBorrador,
  leerMalla,
  obtenerAlcanceMalla,
  obtenerMalla,
  todasLasMallas,
  type AlcanceMalla,
  type ContenidoBorrador,
  type LecturaMalla,
  type ResumenMalla,
} from '../../api/malla.ts';
import { Campo } from '../comunes.tsx';
import EncabezadoPagina, { type Miga } from '../EncabezadoPagina.tsx';
import MensajeError from '../MensajeError.tsx';
import { useNavegacionModulo } from '../navegacion.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';
import { contenidoDesdeVersion } from './modeloMalla.ts';

const FORMATOS = '.xlsx,.csv,.pdf,.jpg,.jpeg,.png,.tif,.tiff';

const contenidoVacio = (alcance?: AlcanceMalla): ContenidoBorrador => ({
  carreraCodigo: alcance?.carreraCodigo ?? null,
  carreraNombre: alcance?.carreraNombre ?? null,
  planCodigo: null,
  vigenteDesde: null,
  duracionAnios: null,
  cantidadSemestres: null,
  materias: [],
});

/** Comienzo de una malla nueva (CU-18): desde un archivo, desde otra versión o en blanco. */
export default function NuevaMalla({
  migas,
  onSesionTerminada,
}: Readonly<{ migas: Miga[]; onSesionTerminada: (e: ErrorApi) => void }>) {
  const { ir } = useNavegacionModulo();
  const [alcance, setAlcance] = useState<AlcanceMalla>();
  const [versiones, setVersiones] = useState<ResumenMalla[]>([]);
  const [archivo, setArchivo] = useState<File>();
  const [lectura, setLectura] = useState<LecturaMalla>();
  const [base, setBase] = useState('');
  const [ocupado, setOcupado] = useState<'leyendo' | 'creando'>();
  const { error, manejar, setError } = useManejoErrores(onSesionTerminada);

  useEffect(() => {
    let vigente = true;
    Promise.all([obtenerAlcanceMalla(), todasLasMallas()])
      .then(([a, v]) => {
        if (!vigente) return;
        setAlcance(a);
        setVersiones(v);
      })
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [manejar]);

  async function intentar(estado: 'leyendo' | 'creando', accion: () => Promise<void>) {
    setOcupado(estado);
    setError(undefined);
    try {
      await accion();
    } catch (e) {
      manejar(e);
    } finally {
      setOcupado(undefined);
    }
  }

  const crear = (obtener: () => Promise<[ContenidoBorrador, number | null]>) =>
    void intentar('creando', async () => {
      const b = await crearBorrador(...(await obtener()));
      ir(`/borradores/${b.resumen.id}`, { reemplazar: true });
    });

  return (
    <div className="seccion">
      <EncabezadoPagina
        titulo="Nueva malla"
        migas={migas}
        descripcion="Se crea un borrador que se guarda mientras lo arma. Cuando el plan esté aprobado, lo registra como versión con su documento."
      />
      <MensajeError error={error} />
      <div className="malla-inicio">
        <form
          className="tarjeta formulario malla-inicio__archivo"
          aria-labelledby="inicio-archivo"
          onSubmit={(e: FormEvent) => {
            e.preventDefault();
            if (archivo) {
              void intentar('leyendo', async () => setLectura(await leerMalla(archivo)));
            } else {
              setError({ mensaje: 'Elija el archivo que quiere leer.', detalles: [] });
            }
          }}
        >
          <h2 id="inicio-archivo" className="subtitulo">
            Desde un archivo
          </h2>
          <Campo
            id="malla-archivo"
            etiqueta="Excel, CSV, PDF o imagen de la malla"
            ayuda="En Excel o CSV se reconocen las columnas Semestre, Sigla, Materia y Prerrequisitos. En un PDF o una imagen se reconocen las materias y su semestre, no las flechas. El archivo solo se lee: no se guarda."
          >
            <input
              id="malla-archivo"
              type="file"
              aria-required="true"
              accept={FORMATOS}
              aria-describedby="malla-archivo-ayuda"
              onChange={(e) => {
                setArchivo(e.target.files?.[0]);
                setLectura(undefined);
              }}
            />
          </Campo>
          {lectura ? (
            <div className="malla-lectura" role="status">
              <p>
                <strong>
                  Se reconocieron {lectura.materias.length} materias
                  {lectura.cantidadSemestres && ` en ${lectura.cantidadSemestres} semestres`}.
                </strong>{' '}
                Todas quedan por comprobar: puede haber errores de lectura.
              </p>
              {lectura.avisos.length > 0 && (
                <ul>
                  {lectura.avisos.map((a) => (
                    <li key={a}>{a}</li>
                  ))}
                </ul>
              )}
              <button
                type="button"
                className="boton boton--primario"
                disabled={ocupado !== undefined}
                onClick={() =>
                  crear(async () => [
                    {
                      ...contenidoVacio(alcance),
                      cantidadSemestres: lectura.cantidadSemestres,
                      materias: lectura.materias,
                    },
                    null,
                  ])
                }
              >
                Crear borrador con estas materias
              </button>
            </div>
          ) : (
            <button
              type="submit"
              className="boton boton--primario"
              disabled={ocupado !== undefined}
            >
              {ocupado === 'leyendo' && <span className="indicador-carga" aria-hidden="true" />}
              {ocupado === 'leyendo' ? 'Leyendo el archivo…' : 'Leer archivo'}
            </button>
          )}
        </form>

        <form
          className="tarjeta formulario"
          aria-labelledby="inicio-version"
          onSubmit={(e: FormEvent) => {
            e.preventDefault();
            crear(async () => [
              contenidoDesdeVersion(await obtenerMalla(Number(base))),
              Number(base),
            ]);
          }}
        >
          <h2 id="inicio-version" className="subtitulo">
            A partir de otra versión
          </h2>
          <Campo
            id="malla-base"
            etiqueta="Versión"
            ayuda={
              versiones.length === 0
                ? 'Todavía no hay versiones registradas.'
                : 'Se copian sus materias y prerrequisitos; esa versión no cambia.'
            }
          >
            <select
              id="malla-base"
              required
              disabled={versiones.length === 0}
              value={base}
              onChange={(e) => setBase(e.target.value)}
            >
              <option value="">Elija una versión</option>
              {versiones.map((v) => (
                <option key={v.id} value={v.id}>
                  {v.carreraCodigo} · {v.planCodigo ?? 'sin plan'} · versión {v.numero}
                </option>
              ))}
            </select>
          </Campo>
          <button
            type="submit"
            className="boton boton--secundario"
            disabled={ocupado !== undefined || versiones.length === 0}
          >
            Copiar a un borrador
          </button>
        </form>

        <section className="tarjeta formulario" aria-labelledby="inicio-blanco">
          <h2 id="inicio-blanco" className="subtitulo">
            En blanco
          </h2>
          <p className="nota">Agregue las materias una por una.</p>
          <button
            type="button"
            className="boton boton--secundario"
            disabled={ocupado !== undefined}
            onClick={() => crear(async () => [contenidoVacio(alcance), null])}
          >
            Empezar en blanco
          </button>
        </section>
      </div>
    </div>
  );
}
