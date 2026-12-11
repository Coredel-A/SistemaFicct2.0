import { useEffect, useState, type FormEvent } from 'react';
import {
  cartasParaImprimir,
  listarCartas,
  registrarCarta,
  rutaCarta,
  type CartaMesa,
  type FiltroCartas,
} from '../../api/cartas.ts';
import type { ErrorApi } from '../../api/cliente.ts';
import type { Pagina } from '../../api/paginacion.ts';
import { fecha } from '../../formato.ts';
import MensajeError from '../MensajeError.tsx';
import { Paginacion } from '../Paginacion.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';

interface Props {
  puedeRegistrar: boolean;
  onSesionTerminada: (error: ErrorApi) => void;
}

const SIN_FILTRO: FiltroCartas = { texto: '', desde: '', hasta: '' };

/**
 * Cartas con que los estudiantes piden una mesa extraordinaria (MOD-07; RF-19, CU-19 parciales).
 * Se guardan para buscarlas y preparar la lista que se envía a CPD; el sistema no verifica a quién
 * le corresponde ni inscribe.
 */
export default function CartasEstudiantes({ puedeRegistrar, onSesionTerminada }: Readonly<Props>) {
  const [escrito, setEscrito] = useState(SIN_FILTRO);
  // Cada búsqueda (o registro) crea un objeto nuevo, con lo que se vuelve a consultar.
  const [consulta, setConsulta] = useState({ filtro: SIN_FILTRO, pagina: 0 });
  const [resultado, setResultado] = useState<Pagina<CartaMesa>>();
  const [registrando, setRegistrando] = useState(false);
  const [imprimible, setImprimible] = useState<CartaMesa[]>();
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);
  const cartas = resultado?.elementos;

  useEffect(() => {
    let vigente = true;
    listarCartas(consulta.filtro, consulta.pagina)
      .then((r) => {
        if (vigente) setResultado(r);
      })
      .catch((e: unknown) => {
        if (vigente) manejar(e);
      });
    return () => {
      vigente = false;
    };
  }, [consulta, manejar]);

  function buscar(e: FormEvent) {
    e.preventDefault();
    setError(undefined);
    setConsulta({ filtro: { ...escrito, texto: escrito.texto.trim() }, pagina: 0 });
  }

  async function prepararLista() {
    setError(undefined);
    try {
      setImprimible(await cartasParaImprimir(consulta.filtro));
    } catch (e) {
      manejar(e);
    }
  }

  if (imprimible) {
    return (
      <section aria-label="Lista imprimible" className="seccion">
        <div className="seccion__encabezado seccion__encabezado--acciones no-imprimir">
          <h1>Lista para CPD</h1>
          <button
            type="button"
            className="boton boton--secundario"
            onClick={() => setImprimible(undefined)}
          >
            Volver
          </button>
          <button type="button" className="boton boton--primario" onClick={() => window.print()}>
            Imprimir
          </button>
        </div>
        <div className="tarjeta">
          <article className="vista-imprimible" aria-label="Solicitudes de mesa extraordinaria">
            <h2>Solicitudes de mesa extraordinaria</h2>
            <p className="vista-imprimible__datos">
              {consulta.filtro.desde && `Desde ${fecha(consulta.filtro.desde)} `}
              {consulta.filtro.hasta && `hasta ${fecha(consulta.filtro.hasta)} `}
              {imprimible.length} {imprimible.length === 1 ? 'carta' : 'cartas'}
            </p>
            <table className="vista-imprimible__tabla">
              <thead>
                <tr>
                  <th scope="col">N.º</th>
                  <th scope="col">Registro</th>
                  <th scope="col">Nombre</th>
                  <th scope="col">Fecha de la carta</th>
                </tr>
              </thead>
              <tbody>
                {imprimible.map((c, i) => (
                  <tr key={c.id}>
                    <td>{i + 1}</td>
                    <td>{c.estudianteRegistro}</td>
                    <td>{c.estudianteNombre}</td>
                    <td>{fecha(c.fecha)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </article>
        </div>
      </section>
    );
  }

  return (
    <section aria-labelledby="titulo-cartas" className="seccion">
      <div className="seccion__encabezado seccion__encabezado--acciones">
        <h1 id="titulo-cartas">Cartas de estudiantes</h1>
        <button
          type="button"
          className="boton boton--secundario"
          disabled={!resultado || resultado.total === 0}
          onClick={() => void prepararLista()}
        >
          Lista para CPD
        </button>
        {puedeRegistrar && !registrando && (
          <button
            type="button"
            className="boton boton--primario"
            onClick={() => setRegistrando(true)}
          >
            Registrar carta
          </button>
        )}
      </div>
      <p className="nota">
        Cartas con que los estudiantes piden una mesa extraordinaria. El sistema no verifica si les
        corresponde; la inscripción se realiza en CPD.
      </p>

      {registrando && (
        <FormularioCarta
          onRegistrada={() => {
            setRegistrando(false);
            setConsulta((c) => ({ ...c, pagina: 0 }));
          }}
          onCancelar={() => setRegistrando(false)}
          onSesionTerminada={onSesionTerminada}
        />
      )}

      <form className="tarjeta filtros" onSubmit={buscar} aria-label="Buscar cartas">
        <div className="campo">
          <label htmlFor="cartas-texto">Nombre o registro</label>
          <input
            id="cartas-texto"
            maxLength={100}
            value={escrito.texto}
            onChange={(e) => setEscrito({ ...escrito, texto: e.target.value })}
          />
        </div>
        <div className="campo">
          <label htmlFor="cartas-desde">Desde</label>
          <input
            id="cartas-desde"
            type="date"
            value={escrito.desde}
            onChange={(e) => setEscrito({ ...escrito, desde: e.target.value })}
          />
        </div>
        <div className="campo">
          <label htmlFor="cartas-hasta">Hasta</label>
          <input
            id="cartas-hasta"
            type="date"
            value={escrito.hasta}
            onChange={(e) => setEscrito({ ...escrito, hasta: e.target.value })}
          />
        </div>
        <div className="filtros__acciones">
          <button type="submit" className="boton boton--primario">
            Buscar
          </button>
        </div>
      </form>

      <MensajeError error={error} />

      <div className="tarjeta tarjeta--tabla">
        <section className="tabla-desplazable" aria-labelledby="titulo-lista-cartas" tabIndex={0}>
          <table>
            <caption id="titulo-lista-cartas">
              Cartas{resultado ? ` (${resultado.total})` : ''}
            </caption>
            <thead>
              <tr>
                <th scope="col">Registro</th>
                <th scope="col">Estudiante</th>
                <th scope="col">Fecha</th>
                <th scope="col">Carta</th>
              </tr>
            </thead>
            <tbody>
              {(cartas === undefined || cartas.length === 0) && !error && (
                <tr>
                  <td colSpan={4} className="tabla__vacia">
                    {cartas === undefined ? 'Cargando…' : 'No hay cartas.'}
                  </td>
                </tr>
              )}
              {cartas?.map((c) => (
                <tr key={c.id}>
                  <td>{c.estudianteRegistro}</td>
                  <td>{c.estudianteNombre}</td>
                  <td>{fecha(c.fecha)}</td>
                  <td>
                    <a className="enlace" href={rutaCarta(c.id)} download>
                      Descargar{' '}
                      <span className="solo-lector">la carta de {c.estudianteNombre}</span>
                    </a>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </section>
        <Paginacion
          resultado={resultado}
          onCambiar={(pagina) => setConsulta((c) => ({ ...c, pagina }))}
        />
      </div>
    </section>
  );
}

function FormularioCarta({
  onRegistrada,
  onCancelar,
  onSesionTerminada,
}: Readonly<{
  onRegistrada: () => void;
  onCancelar: () => void;
  onSesionTerminada: (error: ErrorApi) => void;
}>) {
  const [nombre, setNombre] = useState('');
  const [registro, setRegistro] = useState('');
  const [fechaCarta, setFechaCarta] = useState('');
  const [documento, setDocumento] = useState<File>();
  const [enviando, setEnviando] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);

  async function enviar(e: FormEvent) {
    e.preventDefault();
    if (!documento) {
      setError({ mensaje: 'Adjunte la carta en PDF.', detalles: [] });
      return;
    }
    setEnviando(true);
    setError(undefined);
    try {
      await registrarCarta(
        {
          estudianteNombre: nombre.trim(),
          estudianteRegistro: registro.trim(),
          fecha: fechaCarta,
        },
        documento,
      );
      onRegistrada();
    } catch (err) {
      manejar(err);
      setEnviando(false);
    }
  }

  return (
    <form className="tarjeta formulario" onSubmit={enviar} aria-label="Registrar carta">
      <div className="rejilla-campos">
        <div className="campo">
          <label htmlFor="carta-nombre">Nombre del estudiante</label>
          <input
            id="carta-nombre"
            required
            maxLength={200}
            value={nombre}
            onChange={(e) => setNombre(e.target.value)}
          />
        </div>
        <div className="campo">
          <label htmlFor="carta-registro">Registro</label>
          <input
            id="carta-registro"
            required
            maxLength={20}
            value={registro}
            onChange={(e) => setRegistro(e.target.value)}
          />
        </div>
        <div className="campo">
          <label htmlFor="carta-fecha">Fecha de la carta</label>
          <input
            id="carta-fecha"
            type="date"
            required
            value={fechaCarta}
            onChange={(e) => setFechaCarta(e.target.value)}
          />
        </div>
        <div className="campo">
          <label htmlFor="carta-documento">Carta en PDF</label>
          <input
            id="carta-documento"
            type="file"
            accept=".pdf"
            onChange={(e) => setDocumento(e.target.files?.[0])}
          />
        </div>
      </div>
      <MensajeError error={error} />
      <div className="formulario__acciones">
        <button type="submit" className="boton boton--primario" disabled={enviando}>
          {enviando ? 'Guardando…' : 'Guardar carta'}
        </button>
        <button type="button" className="boton boton--secundario" onClick={onCancelar}>
          Cancelar
        </button>
      </div>
    </form>
  );
}
