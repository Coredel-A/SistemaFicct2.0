import { useEffect, useState } from 'react';
import {
  listarModalidades,
  listarTitulados,
  registrarNumeroTitulo,
  registrarTitulado,
  resumenTitulados,
  rutaActa,
  type ResumenTitulados,
  type Titulado,
} from '../../api/memoria.ts';
import { fecha } from '../../formato.ts';
import CajonFormulario from '../CajonFormulario.tsx';
import { BarraFiltros, Campo, EstadoVacio, type FiltroAplicado } from '../comunes.tsx';
import MensajeError from '../MensajeError.tsx';
import { Paginacion } from '../Paginacion.tsx';
import TablaDatos from '../TablaDatos.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';
import { useNotificar } from '../useNotificar.ts';
import { CabeceraArea, CeldaEstudiante } from './comun.tsx';
import { useListado, type PropsArea } from './useListado.ts';

interface Filtro {
  texto?: string;
  anio?: number;
}

/**
 * Titulados con su acta de defensa (serie 2021–2026 para la acreditación MERCOSUR). El número de
 * título en provisión se agrega una sola vez, cuando llega.
 */
export default function Titulados({ puedeRegistrar, onSesionTerminada }: Readonly<PropsArea>) {
  const notificar = useNotificar();
  const { error, manejar } = useManejoErrores(onSesionTerminada);
  const [filtro, setFiltro] = useState<Filtro>({});
  const [texto, setTexto] = useState('');
  const [anio, setAnio] = useState('');
  const { resultado, setPagina, recargar } = useListado(listarTitulados, filtro, manejar);
  const [resumen, setResumen] = useState<ResumenTitulados>();
  const [recargaResumen, setRecargaResumen] = useState(0);
  const [registrando, setRegistrando] = useState(false);
  const [numerando, setNumerando] = useState<Titulado>();

  useEffect(() => {
    let vigente = true;
    resumenTitulados()
      .then((r) => vigente && setResumen(r))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [recargaResumen, manejar]);

  const aplicados: FiltroAplicado[] = [];
  if (filtro.texto)
    aplicados.push({
      clave: 'texto',
      texto: `«${filtro.texto}»`,
      quitar: () => setFiltro((f) => ({ ...f, texto: undefined })),
    });
  if (filtro.anio)
    aplicados.push({
      clave: 'anio',
      texto: `Año ${filtro.anio}`,
      quitar: () => setFiltro((f) => ({ ...f, anio: undefined })),
    });

  return (
    <>
      <CabeceraArea
        titulo="Titulados"
        descripcion="Estudiantes que defendieron, con su modalidad, nota y acta. El número de título se agrega cuando llega."
        accion={
          puedeRegistrar && (
            <button
              type="button"
              className="boton boton--primario"
              onClick={() => setRegistrando(true)}
            >
              Registrar titulado
            </button>
          )
        }
      />
      <BarraFiltros
        etiqueta="Buscar titulados"
        onBuscar={() => {
          setPagina(0);
          setFiltro({ texto: texto.trim() || undefined, anio: Number(anio) || undefined });
        }}
        aplicados={aplicados}
        principales={
          <>
            <Campo id="titulados-texto" etiqueta="Nombre o registro" completo>
              <input
                id="titulados-texto"
                type="search"
                maxLength={200}
                value={texto}
                onChange={(e) => setTexto(e.target.value)}
              />
            </Campo>
            <Campo id="titulados-anio" etiqueta="Año de defensa">
              <input
                id="titulados-anio"
                type="number"
                min={2000}
                max={2100}
                value={anio}
                onChange={(e) => setAnio(e.target.value)}
              />
            </Campo>
          </>
        }
      />
      <MensajeError error={error} />
      <TablaDatos
        titulo="Titulados"
        total={resultado?.total}
        filas={resultado?.elementos}
        error={Boolean(error)}
        clave={(t) => t.id}
        vacio={
          <EstadoVacio titulo="Sin titulados" icono="docente">
            No hay titulados con ese filtro.
          </EstadoVacio>
        }
        columnas={[
          {
            titulo: 'Estudiante',
            celda: (t) => (
              <CeldaEstudiante nombre={t.estudianteNombre} registro={t.estudianteRegistro} />
            ),
          },
          { titulo: 'Modalidad', celda: (t) => t.modalidad },
          { titulo: 'Defensa', celda: (t) => fecha(t.fechaDefensa) },
          { titulo: 'Nota', celda: (t) => t.notaFinal, clase: 'tabla__numero' },
          {
            titulo: 'N.º de título',
            celda: (t) =>
              t.numeroTitulo ??
              (puedeRegistrar ? (
                <button
                  type="button"
                  className="boton boton--secundario boton--pequeno"
                  onClick={() => setNumerando(t)}
                >
                  Registrar número <span className="solo-lector">de {t.estudianteNombre}</span>
                </button>
              ) : (
                'En trámite'
              )),
          },
          {
            titulo: <span className="solo-lector">Acta</span>,
            clase: 'tabla__acciones',
            celda: (t) => (
              <a className="enlace" href={rutaActa(t.id)} download>
                Acta <span className="solo-lector">de {t.estudianteNombre}</span>
              </a>
            ),
          },
        ]}
        pie={<Paginacion resultado={resultado} onCambiar={setPagina} />}
      />
      {resumen && <TablaResumen resumen={resumen} />}
      {registrando && (
        <FormularioTitulado
          onCerrar={() => setRegistrando(false)}
          onRegistrado={(t) => {
            setRegistrando(false);
            recargar();
            setRecargaResumen((n) => n + 1);
            notificar(`Titulado ${t.estudianteNombre} registrado.`);
          }}
          onSesionTerminada={onSesionTerminada}
        />
      )}
      {numerando && (
        <FormularioNumero
          titulado={numerando}
          onCerrar={() => setNumerando(undefined)}
          onRegistrado={() => {
            setNumerando(undefined);
            recargar();
            notificar('Número de título registrado.');
          }}
          onSesionTerminada={onSesionTerminada}
        />
      )}
    </>
  );
}

/** Cantidad de titulados por modalidad (filas) y año (columnas) del periodo de acreditación. */
function TablaResumen({ resumen }: Readonly<{ resumen: ResumenTitulados }>) {
  const anios = Array.from(
    { length: resumen.hasta - resumen.desde + 1 },
    (_, i) => resumen.desde + i,
  );
  const modalidades = [...new Set(resumen.filas.map((f) => f.modalidad))].sort((a, b) =>
    a.localeCompare(b, 'es'),
  );
  const cantidad = (modalidad: string | null, anio: number | null) =>
    resumen.filas
      .filter(
        (f) =>
          (modalidad === null || f.modalidad === modalidad) && (anio === null || f.anio === anio),
      )
      .reduce((s, f) => s + f.cantidad, 0);
  const filas = [...modalidades.map((m) => ({ modalidad: m })), { modalidad: null }];

  return (
    <TablaDatos
      titulo={`Titulados por año y modalidad (${resumen.desde}–${resumen.hasta})`}
      filas={modalidades.length === 0 ? [] : filas}
      clave={(f) => f.modalidad ?? 'total'}
      vacio="Sin titulados en el periodo."
      columnas={[
        {
          titulo: 'Modalidad',
          celda: (f) => (f.modalidad === null ? <strong>Total</strong> : f.modalidad),
        },
        ...anios.map((a) => ({
          titulo: String(a),
          clase: 'tabla__numero',
          celda: (f: { modalidad: string | null }) => cantidad(f.modalidad, a),
        })),
        {
          titulo: 'Total',
          clase: 'tabla__numero',
          celda: (f) => <strong>{cantidad(f.modalidad, null)}</strong>,
        },
      ]}
    />
  );
}

function FormularioTitulado({
  onCerrar,
  onRegistrado,
  onSesionTerminada,
}: Readonly<{
  onCerrar: () => void;
  onRegistrado: (t: Titulado) => void;
  onSesionTerminada: PropsArea['onSesionTerminada'];
}>) {
  const [nombre, setNombre] = useState('');
  const [registro, setRegistro] = useState('');
  const [modalidad, setModalidad] = useState('');
  const [defensa, setDefensa] = useState('');
  const [nota, setNota] = useState('');
  const [acta, setActa] = useState<File>();
  const [modalidades, setModalidades] = useState<string[]>([]);
  const [enviando, setEnviando] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);

  useEffect(() => {
    let vigente = true;
    listarModalidades()
      .then((m) => vigente && setModalidades(m))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [manejar]);

  async function enviar() {
    if (!acta) return;
    setEnviando(true);
    setError(undefined);
    try {
      onRegistrado(
        await registrarTitulado(
          {
            estudianteNombre: nombre.trim(),
            estudianteRegistro: registro.trim(),
            modalidad: modalidad.trim(),
            fechaDefensa: defensa,
            notaFinal: Number(nota),
            observacion: null,
          },
          acta,
        ),
      );
    } catch (err) {
      manejar(err);
      setEnviando(false);
    }
  }

  return (
    <CajonFormulario
      titulo="Registrar titulado"
      subtitulo="Un registro por estudiante. El acta de defensa en PDF es obligatoria."
      sucio={[nombre, registro, modalidad, defensa, nota].some((v) => v !== '') || !!acta}
      ocupado={enviando}
      habilitado={acta !== undefined}
      error={error}
      textoEnviar="Registrar titulado"
      onEnviar={() => void enviar()}
      onCerrar={onCerrar}
    >
      <Campo id="titulado-nombre" etiqueta="Nombre del estudiante">
        <input
          id="titulado-nombre"
          required
          maxLength={200}
          value={nombre}
          onChange={(e) => setNombre(e.target.value)}
        />
      </Campo>
      <Campo id="titulado-registro" etiqueta="Registro universitario">
        <input
          id="titulado-registro"
          required
          maxLength={20}
          value={registro}
          onChange={(e) => setRegistro(e.target.value)}
        />
      </Campo>
      <Campo
        id="titulado-modalidad"
        etiqueta="Modalidad de titulación"
        ayuda="Elija una ya usada o escriba otra."
      >
        <input
          id="titulado-modalidad"
          required
          maxLength={100}
          list="titulado-modalidades"
          value={modalidad}
          onChange={(e) => setModalidad(e.target.value)}
        />
        <datalist id="titulado-modalidades">
          {modalidades.map((m) => (
            <option key={m} value={m} />
          ))}
        </datalist>
      </Campo>
      <Campo id="titulado-defensa" etiqueta="Fecha de defensa">
        <input
          id="titulado-defensa"
          type="date"
          required
          value={defensa}
          onChange={(e) => setDefensa(e.target.value)}
        />
      </Campo>
      <Campo id="titulado-nota" etiqueta="Nota final (0–100)">
        <input
          id="titulado-nota"
          type="number"
          required
          min={0}
          max={100}
          step="0.01"
          value={nota}
          onChange={(e) => setNota(e.target.value)}
        />
      </Campo>
      <Campo id="titulado-acta" etiqueta="Acta de defensa (PDF)">
        <input
          id="titulado-acta"
          type="file"
          accept=".pdf,application/pdf"
          onChange={(e) => setActa(e.target.files?.[0])}
        />
      </Campo>
    </CajonFormulario>
  );
}

function FormularioNumero({
  titulado,
  onCerrar,
  onRegistrado,
  onSesionTerminada,
}: Readonly<{
  titulado: Titulado;
  onCerrar: () => void;
  onRegistrado: () => void;
  onSesionTerminada: PropsArea['onSesionTerminada'];
}>) {
  const [numero, setNumero] = useState('');
  const [enviando, setEnviando] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);

  async function enviar() {
    setEnviando(true);
    setError(undefined);
    try {
      await registrarNumeroTitulo(titulado.id, numero.trim());
      onRegistrado();
    } catch (err) {
      manejar(err);
      setEnviando(false);
    }
  }

  return (
    <CajonFormulario
      titulo="Registrar número de título"
      subtitulo={`${titulado.estudianteNombre}. Se registra una sola vez y no se modifica.`}
      sucio={numero !== ''}
      ocupado={enviando}
      error={error}
      textoEnviar="Registrar número"
      onEnviar={() => void enviar()}
      onCerrar={onCerrar}
    >
      <Campo id="titulo-numero" etiqueta="Número de título en provisión nacional">
        <input
          id="titulo-numero"
          required
          maxLength={60}
          value={numero}
          onChange={(e) => setNumero(e.target.value)}
        />
      </Campo>
    </CajonFormulario>
  );
}
