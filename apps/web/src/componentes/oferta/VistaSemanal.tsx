import { franjasDe, type Franja } from './franjas.ts';
import { DIAS, minutos } from './horario.ts';
import type { GrupoVista } from './modelo.ts';

interface Props {
  grupos: GrupoVista[];
  /** Días que se dibujan (1 = lunes … 7 = domingo). */
  dias: number[];
  /** Grupos con alguna advertencia: se marcan en la vista. */
  conAdvertencia: ReadonlySet<string>;
  /** Color (0–9) de un grupo. */
  colorDe: (grupo: GrupoVista) => number;
  onAbrir: (franja: Franja) => void;
}

/** Altura en píxeles de una hora y de cada línea de un bloque. */
const ALTO_HORA = 64;
const ALTO_LINEA = 17;

interface Bloque extends Franja {
  inicio: number;
  fin: number;
  /** Posición y ancho en la columna del día, de 0 a 1. */
  izquierda: number;
  ancho: number;
}

/** Desde cuántos cruces una franja se dibuja angosta, para no comprimir a las demás. */
const CRUCES_LARGA = 4;

/**
 * Ubica las franjas de un día: las que se cruzan quedan lado a lado y cada una ocupa el espacio
 * libre a su derecha. Una franja que abarca muchas otras va al final y angosta.
 */
function repartir(franjas: Franja[]): Bloque[] {
  const items = franjas.map((f) => ({
    ...f,
    inicio: minutos(f.horaInicio),
    fin: minutos(f.horaFin),
    carril: 0,
  }));
  type Item = (typeof items)[number];
  const seCruza = (a: Item, b: Item) => a !== b && a.inicio < b.fin && b.inicio < a.fin;

  const racimos: Item[][] = [];
  let fin = -1;
  for (const x of items) {
    const ultimo = racimos.at(-1);
    if (ultimo && x.inicio < fin) ultimo.push(x);
    else racimos.push([x]);
    fin = Math.max(fin, x.fin);
  }

  return racimos.flatMap((racimo) => {
    const larga = (x: Item) => racimo.filter((y) => seCruza(x, y)).length >= CRUCES_LARGA;
    const ubicar = (lista: Item[], desde: number) => {
      let carriles = desde;
      lista.forEach((x, i) => {
        const ocupados = lista
          .slice(0, i)
          .filter((y) => seCruza(x, y))
          .map((y) => y.carril);
        x.carril = desde;
        while (ocupados.includes(x.carril)) x.carril++;
        carriles = Math.max(carriles, x.carril + 1);
      });
      return carriles;
    };
    const normales = ubicar(
      racimo.filter((x) => !larga(x)),
      0,
    );
    const total = ubicar(racimo.filter(larga), normales);
    // Con todas largas no hay a quién dejar lugar: se reparten por igual.
    const pesoLarga = normales === 0 ? 1 : 0.35;
    const suma = normales + (total - normales) * pesoLarga;
    const borde = (c: number) =>
      (Math.min(c, normales) + Math.max(0, c - normales) * pesoLarga) / suma;
    return racimo.map(({ carril, ...x }) => {
      let hasta = carril + 1;
      const limite = carril < normales ? normales : total;
      const libre = (c: number) =>
        !racimo.some((y) => y.carril === c && x.inicio < y.fin && y.inicio < x.fin);
      while (hasta < limite && libre(hasta)) hasta++;
      return { ...x, izquierda: borde(carril), ancho: borde(hasta) - borde(carril) };
    });
  });
}

/**
 * Vista semanal (FEAT-ACAD-001, criterio 6). Los grupos con el mismo horario se reúnen en un bloque
 * que se abre para ver su detalle; la vista no resuelve ni oculta los cruces.
 */
export default function VistaSemanal({
  grupos,
  dias,
  conAdvertencia,
  colorDe,
  onAbrir,
}: Readonly<Props>) {
  const franjas = franjasDe(grupos).filter((f) => dias.includes(f.dia));
  if (franjas.length === 0) {
    return <p className="nota semana__vacia">No hay sesiones para mostrar con estos filtros.</p>;
  }
  const desde = Math.floor(Math.min(...franjas.map((f) => minutos(f.horaInicio))) / 60);
  const hasta = Math.ceil(Math.max(...franjas.map((f) => minutos(f.horaFin))) / 60);
  const horas = Array.from({ length: hasta - desde }, (_, i) => desde + i);
  const alto = (hasta - desde) * ALTO_HORA;
  const unDia = dias.length === 1;

  return (
    <div className="semana" tabIndex={0} role="group" aria-label="Horario semanal">
      <div
        className={`semana__cuadricula${unDia ? ' semana__cuadricula--dia' : ''}`}
        style={{ gridTemplateColumns: `3.25rem repeat(${dias.length}, minmax(0, 1fr))` }}
      >
        <div className="semana__esquina" aria-hidden="true" />
        {dias.map((d) => (
          <div key={d} className="semana__dia-titulo" aria-hidden="true">
            {DIAS[d - 1]}
          </div>
        ))}
        <div className="semana__horas" style={{ height: alto }} aria-hidden="true">
          {horas.map((h) => (
            <span key={h} style={{ top: (h - desde) * ALTO_HORA }}>
              {String(h).padStart(2, '0')}:00
            </span>
          ))}
        </div>
        {dias.map((d) => (
          <ul
            key={d}
            className="semana__columna"
            style={{ height: alto, backgroundSize: `100% ${ALTO_HORA}px` }}
            aria-label={DIAS[d - 1]}
          >
            {repartir(franjas.filter((f) => f.dia === d)).map((b) => {
              const altura = ((b.fin - b.inicio) / 60) * ALTO_HORA - 3;
              const alerta = b.grupos.some((g) => conAdvertencia.has(g.clave));
              const [unico] = b.grupos;
              const solo = b.grupos.length === 1 && unico ? unico : undefined;
              const orden = [...b.grupos].sort((x, y) =>
                `${x.materiaSigla} ${x.codigo}`.localeCompare(`${y.materiaSigla} ${y.codigo}`),
              );
              // Cuántos grupos caben bajo el encabezado del bloque; el resto se resume.
              const porLinea = unDia ? Math.max(1, Math.floor(6 * b.ancho)) : 1;
              const lineas = Math.max(0, Math.floor((altura - 25) / ALTO_LINEA));
              const caben =
                orden.length <= lineas * porLinea
                  ? orden.length
                  : Math.max(0, (lineas - 1) * porLinea);
              return (
                <li
                  key={`${b.inicio}-${b.fin}`}
                  className="semana__sitio"
                  style={{
                    top: ((b.inicio - desde * 60) / 60) * ALTO_HORA,
                    height: altura,
                    left: `calc(${b.izquierda * 100}% + 2px)`,
                    width: `calc(${b.ancho * 100}% - 4px)`,
                  }}
                >
                  <button
                    type="button"
                    className={`semana__bloque${solo ? ` semana__bloque--s${colorDe(solo)}` : ''}${alerta ? ' semana__bloque--alerta' : ''}`}
                    title={orden.map((g) => `${g.materiaSigla} · ${g.codigo}`).join(', ')}
                    onClick={() => onAbrir({ ...b, grupos: orden })}
                  >
                    <span className="semana__bloque-hora">
                      <span>
                        {b.horaInicio}
                        <span className="semana__fin">–{b.horaFin}</span>
                      </span>
                      {!solo && <b>{b.grupos.length}</b>}
                    </span>
                    {solo ? (
                      <>
                        <span className="semana__bloque-titulo">
                          {solo.materiaSigla} · {solo.codigo}
                        </span>
                        <span className="semana__bloque-docente">{solo.materiaNombre}</span>
                        <span className="semana__bloque-docente">
                          {solo.docente?.nombreCompleto ?? 'Sin docente'}
                        </span>
                      </>
                    ) : (
                      <span className="semana__grupos">
                        {orden.slice(0, caben).map((g) => (
                          <span key={g.clave} className="semana__grupo">
                            <i className={`semana__punto semana__bloque--s${colorDe(g)}`} />
                            {g.materiaSigla} · {g.codigo}
                          </span>
                        ))}
                        {orden.length > caben && (
                          <span className="semana__grupo semana__grupo--mas">
                            {caben > 0 ? `y ${orden.length - caben} más` : `${orden.length} grupos`}
                          </span>
                        )}
                      </span>
                    )}
                    {alerta && <span className="solo-lector"> (con advertencia)</span>}
                  </button>
                </li>
              );
            })}
          </ul>
        ))}
      </div>
    </div>
  );
}
