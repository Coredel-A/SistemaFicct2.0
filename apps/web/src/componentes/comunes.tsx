import { useState, type FormEvent, type ReactNode } from 'react';
import { Link } from 'react-router';
import Icono, { type NombreIcono } from './Icono.tsx';

export type Tono = 'exito' | 'aviso' | 'error' | 'info' | 'neutra' | 'apagada';

/** Estado con color y texto: el color nunca es el único indicio (estándares §3.1). */
export function Etiqueta({ tono, children }: Readonly<{ tono: Tono; children: ReactNode }>) {
  return <span className={`etiqueta etiqueta--${tono}`}>{children}</span>;
}

/** Vista sin datos: qué falta y, si corresponde, cómo empezar (estándares §4.6). */
export function EstadoVacio({
  titulo,
  children,
  accion,
  icono = 'documento',
}: Readonly<{ titulo: string; children?: ReactNode; accion?: ReactNode; icono?: NombreIcono }>) {
  return (
    <div className="vacio">
      <span className="vacio__icono">
        <Icono nombre={icono} />
      </span>
      <p className="vacio__titulo">{titulo}</p>
      {children && <p className="nota">{children}</p>}
      {accion}
    </div>
  );
}

/** Campo de formulario: etiqueta visible, control, ayuda y marca de opcional (estándares §4.3). */
export function Campo({
  id,
  etiqueta,
  ayuda,
  error,
  opcional = false,
  completo = false,
  children,
}: Readonly<{
  id: string;
  etiqueta: string;
  ayuda?: ReactNode;
  /** Se muestra junto al campo; el control lo enlaza con `aria-describedby="<id>-error"`. */
  error?: string;
  opcional?: boolean;
  /** Ocupa toda la fila. */
  completo?: boolean;
  children: ReactNode;
}>) {
  return (
    <div className={`campo${completo ? ' campo--completo' : ''}`}>
      <label htmlFor={id}>
        {etiqueta}
        {opcional && <span className="campo__opcional"> (opcional)</span>}
      </label>
      {children}
      {ayuda && (
        <p id={`${id}-ayuda`} className="campo__ayuda">
          {ayuda}
        </p>
      )}
      {error && (
        <p id={`${id}-error`} className="campo__error">
          {error}
        </p>
      )}
    </div>
  );
}

export interface FiltroAplicado {
  clave: string;
  texto: string;
  quitar: () => void;
}

/**
 * Búsqueda de un listado: los filtros principales a la vista, el resto desplegable y los
 * aplicados visibles para quitarlos de a uno (estándares §4.4).
 */
export function BarraFiltros({
  etiqueta,
  onBuscar,
  principales,
  adicionales,
  aplicados = [],
  onLimpiar,
}: Readonly<{
  etiqueta: string;
  onBuscar: () => void;
  principales: ReactNode;
  adicionales?: ReactNode;
  aplicados?: FiltroAplicado[];
  onLimpiar?: () => void;
}>) {
  const [mas, setMas] = useState(false);
  return (
    <form
      role="search"
      aria-label={etiqueta}
      className="barra-filtros"
      onSubmit={(e: FormEvent) => {
        e.preventDefault();
        onBuscar();
      }}
    >
      <div className="barra-filtros__fila">
        {principales}
        <div className="barra-filtros__acciones">
          {adicionales && (
            <button
              type="button"
              className="boton boton--claro-fondo"
              aria-expanded={mas}
              onClick={() => setMas((v) => !v)}
            >
              {mas ? 'Menos filtros' : 'Más filtros'}
            </button>
          )}
          <button type="submit" className="boton boton--secundario">
            Buscar
          </button>
        </div>
      </div>
      {adicionales && mas && <div className="barra-filtros__mas">{adicionales}</div>}
      {aplicados.length > 0 && (
        <div className="barra-filtros__aplicados">
          <span className="nota">Filtros aplicados:</span>
          <ul>
            {aplicados.map((f) => (
              <li key={f.clave}>
                <button
                  type="button"
                  className="ficha-filtro"
                  onClick={f.quitar}
                  aria-label={`Quitar filtro ${f.texto}`}
                >
                  {f.texto}
                  <Icono nombre="cerrar" />
                </button>
              </li>
            ))}
          </ul>
          {onLimpiar && (
            <button type="button" className="enlace" onClick={onLimpiar}>
              Quitar todos
            </button>
          )}
        </div>
      )}
    </form>
  );
}

export interface Hito {
  id: number | string;
  titulo: ReactNode;
  /** Fecha y autor. */
  meta: ReactNode;
  /** Marca de color del hito; por defecto, azul. */
  tono?: 'exito' | 'aviso' | 'error' | 'neutra';
  children?: ReactNode;
}

/** Historial de actuaciones en orden, con quién y cuándo (estándares, patrón P2). */
export function LineaDeTiempo({ hitos }: Readonly<{ hitos: Hito[] }>) {
  return (
    <ol className="historial">
      {hitos.map((h) => (
        <li key={h.id} className={`historial__item${h.tono ? ` historial__item--${h.tono}` : ''}`}>
          <p className="historial__cabecera">
            <strong>{h.titulo}</strong>
            <span className="nota nota--pequena">{h.meta}</span>
          </p>
          {h.children}
        </li>
      ))}
    </ol>
  );
}

/** Lista de datos «etiqueta: valor» (consulta). */
export function Datos({
  filas,
  columnas = false,
}: Readonly<{ filas: [string, ReactNode][]; columnas?: boolean }>) {
  return (
    <dl className={`datos${columnas ? '' : ' datos--lista'}`}>
      {filas.map(([etiqueta, valor]) => (
        <div key={etiqueta} className="datos__fila">
          <dt>{etiqueta}</dt>
          <dd>{valor === null || valor === undefined || valor === '' ? '—' : valor}</dd>
        </div>
      ))}
    </dl>
  );
}

/** Cifra de resumen; con `ruta`, lleva al listado que la explica (estándares, patrones P3 y P5). */
export function Indicador({
  icono,
  valor,
  titulo,
  detalle,
  tono,
  ruta,
}: Readonly<{
  icono: NombreIcono;
  valor: ReactNode;
  titulo: string;
  detalle?: ReactNode;
  tono?: 'bien' | 'aviso' | 'critico';
  ruta?: string;
}>) {
  const contenido = (
    <>
      <Icono nombre={tono === 'bien' ? 'correcto' : icono} />
      <div>
        <strong>{valor}</strong> <span>{titulo}</span>
        {detalle && <small>{detalle}</small>}
      </div>
    </>
  );
  return (
    <li
      className={`indicador${tono ? ` indicador--${tono}` : ''}${ruta ? ' indicador--enlace' : ''}`}
    >
      {ruta ? <Link to={ruta}>{contenido}</Link> : contenido}
    </li>
  );
}
