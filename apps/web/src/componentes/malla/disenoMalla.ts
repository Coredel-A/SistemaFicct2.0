import type { Enlace, Nodo } from './modeloMalla.ts';

/**
 * Diseño determinista del diagrama de la malla: posiciones de columnas y tarjetas, y trazado de
 * las conexiones. Las líneas son ortogonales y solo recorren los canales entre columnas y los
 * pasillos entre filas, de modo que nunca atraviesan una tarjeta. No altera ni interpreta las
 * relaciones: cada par origen → destino registrado se dibuja una sola vez.
 */

export const MEDIDAS = {
  anchoTarjeta: 184,
  altoTarjeta: 92,
  separacionColumnas: 76,
  separacionFilas: 30,
  margen: 40,
  altoTitulo: 32,
} as const;

export type Medidas = Record<keyof typeof MEDIDAS, number>;

export interface Punto {
  x: number;
  y: number;
}

export interface Caja {
  x: number;
  y: number;
  ancho: number;
  alto: number;
}

export interface ColumnaDiseno {
  clave: string;
  titulo: string;
  x: number;
  materias: Nodo[];
}

export interface TarjetaDiseno extends Caja {
  materia: Nodo;
  columna: number;
  fila: number;
}

export interface ConexionDiseno {
  clave: string;
  origen: string;
  destino: string;
  puntos: Punto[];
}

export interface DisenoMalla {
  ancho: number;
  alto: number;
  columnas: ColumnaDiseno[];
  tarjetas: Map<string, TarjetaDiseno>;
  conexiones: ConexionDiseno[];
}

/**
 * Agrupa por semestre; las materias sin semestre van en una columna final. Con
 * `semestres`, también se muestran como columnas vacías los semestres 1..N que no tengan materias.
 */
export function agruparColumnas(materias: Nodo[], semestres?: number | null) {
  const porSemestre = new Map<number, Nodo[]>();
  for (let s = 1; s <= (semestres ?? 0); s++) porSemestre.set(s, []);
  const sinSemestre: Nodo[] = [];
  for (const m of materias) {
    if (m.semestre === null) sinSemestre.push(m);
    else porSemestre.set(m.semestre, [...(porSemestre.get(m.semestre) ?? []), m]);
  }
  const lista = [...porSemestre.entries()]
    .sort(([a], [b]) => a - b)
    .map(([semestre, items]) => ({ clave: `s${semestre}`, titulo: `Semestre ${semestre}`, items }));
  if (sinSemestre.length > 0) {
    const titulo = sinSemestre.every((m) => m.electiva) ? 'Electivas sin semestre' : 'Sin semestre';
    lista.push({ clave: 'sin', titulo, items: sinSemestre });
  }
  return lista;
}

/** Relaciones únicas por par origen → destino, solo entre materias presentes en la versión. */
export function relacionesUnicas(materias: Nodo[], relaciones: Enlace[]) {
  const claves = new Set(materias.map((m) => m.clave));
  const vistas = new Set<string>();
  const unicas: Enlace[] = [];
  for (const r of relaciones) {
    const clave = `${r.origen}>${r.destino}`;
    if (r.origen === r.destino || !claves.has(r.origen) || !claves.has(r.destino)) continue;
    if (vistas.has(clave)) continue;
    vistas.add(clave);
    unicas.push(r);
  }
  return unicas;
}

export interface FilaPrerrequisito {
  /** Materia que figura como prerrequisito. */
  materia: string;
  /** Materias que la requieren, sin repetir y en el orden de la malla. */
  requeridaPor: string[];
}

/**
 * Una fila por materia que es prerrequisito de otras, con todas las que la requieren. Las filas y
 * las materias de cada fila siguen el orden de la malla (semestre y orden registrado).
 */
export function prerrequisitosPorMateria(
  materias: Nodo[],
  relaciones: Enlace[],
): FilaPrerrequisito[] {
  const posicion = new Map(
    [...materias]
      .sort(
        (a, b) => (a.semestre ?? Number.MAX_SAFE_INTEGER) - (b.semestre ?? Number.MAX_SAFE_INTEGER),
      )
      .map((m, i) => [m.clave, i]),
  );
  const orden = (clave: string) => posicion.get(clave) ?? Number.MAX_SAFE_INTEGER;
  const filas = new Map<string, Set<string>>();
  for (const r of relaciones) {
    if (r.origen === r.destino) continue;
    filas.set(r.origen, (filas.get(r.origen) ?? new Set()).add(r.destino));
  }
  return [...filas.entries()]
    .sort(([a], [b]) => orden(a) - orden(b) || a.localeCompare(b))
    .map(([materia, destinos]) => ({
      materia,
      requeridaPor: [...destinos].sort((a, b) => orden(a) - orden(b) || a.localeCompare(b)),
    }));
}

/** «A», «A y B», «A, B y C». */
export function unirConY(partes: string[]): string {
  if (partes.length <= 1) return partes.join('');
  return `${partes.slice(0, -1).join(', ')} y ${partes[partes.length - 1]}`;
}

/** Reparte `n` posiciones dentro de [a, b], dejando aire en los extremos. */
function repartir(a: number, b: number, n: number, i: number) {
  return a + ((b - a) * (i + 1)) / (n + 1);
}

export function disenarMalla(
  materias: Nodo[],
  relaciones: Enlace[],
  semestres?: number | null,
  M: Medidas = MEDIDAS,
): DisenoMalla {
  const grupos = agruparColumnas(materias, semestres);
  const paso = M.anchoTarjeta + M.separacionColumnas;
  const pasoFila = M.altoTarjeta + M.separacionFilas;
  const inicioFilas = M.margen + M.altoTitulo + M.separacionFilas;
  const filas = Math.max(1, ...grupos.map((g) => g.items.length));
  const nCols = grupos.length;

  const xColumna = (c: number) => M.margen + c * paso;
  const yFila = (f: number) => inicioFilas + f * pasoFila;

  const columnas: ColumnaDiseno[] = grupos.map((g, c) => ({
    clave: g.clave,
    titulo: g.titulo,
    x: xColumna(c),
    materias: g.items,
  }));
  const tarjetas = new Map<string, TarjetaDiseno>();
  grupos.forEach((g, c) =>
    g.items.forEach((m, f) =>
      tarjetas.set(m.clave, {
        materia: m,
        columna: c,
        fila: f,
        x: xColumna(c),
        y: yFila(f),
        ancho: M.anchoTarjeta,
        alto: M.altoTarjeta,
      }),
    ),
  );

  const ancho =
    M.margen * 2 + nCols * M.anchoTarjeta + Math.max(0, nCols - 1) * M.separacionColumnas;
  const alto = yFila(filas) + M.margen / 2;

  // Canal k: franja vertical a la izquierda de la columna k (k = nCols es el margen derecho).
  const canal = (k: number): [number, number] => [
    k === 0 ? 0 : xColumna(k - 1) + M.anchoTarjeta,
    k === nCols ? ancho : xColumna(k),
  ];
  // Pasillo j: franja horizontal encima de la fila j (j = filas es la franja final).
  const pasillo = (j: number): [number, number] => [yFila(j) - M.separacionFilas, yFila(j)];

  const unicas = relacionesUnicas(materias, relaciones).map((r) => ({
    r,
    a: tarjetas.get(r.origen) as TarjetaDiseno,
    b: tarjetas.get(r.destino) as TarjetaDiseno,
  }));

  // Puertos: cada conexión tiene su propio punto en el borde, ordenados por el otro extremo.
  const salidas = new Map<string, typeof unicas>();
  const entradas = new Map<string, typeof unicas>();
  for (const u of unicas) {
    salidas.set(u.r.origen, [...(salidas.get(u.r.origen) ?? []), u]);
    entradas.set(u.r.destino, [...(entradas.get(u.r.destino) ?? []), u]);
  }
  const orden = (p: TarjetaDiseno, q: TarjetaDiseno) => p.y - q.y || p.x - q.x;
  const puerto = new Map<(typeof unicas)[number], { salida: number; entrada: number }>();
  for (const lista of salidas.values()) {
    lista.sort((u, v) => orden(u.b, v.b));
    lista.forEach((u, i) => {
      const y = repartir(u.a.y, u.a.y + u.a.alto, lista.length, i);
      puerto.set(u, { salida: y, entrada: 0 });
    });
  }
  for (const lista of entradas.values()) {
    lista.sort((u, v) => orden(u.a, v.a));
    lista.forEach((u, i) => {
      const p = puerto.get(u) as { salida: number; entrada: number };
      p.entrada = repartir(u.b.y, u.b.y + u.b.alto, lista.length, i);
    });
  }

  // Pistas: en cada canal, una por destino que entra y una por origen que sale (líneas largas);
  // en cada pasillo, una por conexión.
  const pistasCanal = new Map<number, string[]>();
  const pistasPasillo = new Map<number, string[]>();
  const usar = (mapa: Map<number, string[]>, k: number, clave: string) => {
    const lista = mapa.get(k) ?? [];
    if (!lista.includes(clave)) lista.push(clave);
    mapa.set(k, lista);
  };
  const planes = unicas.map((u) => {
    const kSalida = u.a.columna + 1;
    const kEntrada = u.b.columna;
    if (kSalida === kEntrada) {
      usar(pistasCanal, kEntrada, `e:${u.r.destino}`);
      return { u, kSalida, kEntrada, pasilloJ: undefined as number | undefined };
    }
    const pasilloJ = u.a.fila < u.b.fila ? u.b.fila : u.a.fila > u.b.fila ? u.b.fila + 1 : u.b.fila;
    usar(pistasCanal, kSalida, `s:${u.r.origen}`);
    usar(pistasCanal, kEntrada, `e:${u.r.destino}`);
    usar(pistasPasillo, pasilloJ, `${u.r.origen}>${u.r.destino}`);
    return { u, kSalida, kEntrada, pasilloJ };
  });
  // Las pistas de salida quedan junto a la columna de origen y las de entrada junto al destino.
  for (const lista of pistasCanal.values()) {
    lista.sort((p, q) => (p[0] === q[0] ? 0 : p[0] === 's' ? -1 : 1));
  }
  const xPista = (k: number, clave: string) => {
    const lista = pistasCanal.get(k) as string[];
    const [a, b] = canal(k);
    return repartir(a + 6, b - 6, lista.length, lista.indexOf(clave));
  };
  const yPasillo = (j: number, clave: string) => {
    const lista = pistasPasillo.get(j) as string[];
    const [a, b] = pasillo(j);
    return repartir(a + 3, b - 3, lista.length, lista.indexOf(clave));
  };

  const conexiones: ConexionDiseno[] = planes.map(({ u, kSalida, kEntrada, pasilloJ }) => {
    const p = puerto.get(u) as { salida: number; entrada: number };
    const x1 = u.a.x + u.a.ancho;
    const x2 = u.b.x;
    const tx2 = xPista(kEntrada, `e:${u.r.destino}`);
    let puntos: Punto[];
    if (pasilloJ === undefined) {
      puntos = [
        { x: x1, y: p.salida },
        { x: tx2, y: p.salida },
        { x: tx2, y: p.entrada },
        { x: x2, y: p.entrada },
      ];
    } else {
      const tx1 = xPista(kSalida, `s:${u.r.origen}`);
      const ty = yPasillo(pasilloJ, `${u.r.origen}>${u.r.destino}`);
      puntos = [
        { x: x1, y: p.salida },
        { x: tx1, y: p.salida },
        { x: tx1, y: ty },
        { x: tx2, y: ty },
        { x: tx2, y: p.entrada },
        { x: x2, y: p.entrada },
      ];
    }
    return {
      clave: `${u.r.origen}>${u.r.destino}`,
      origen: u.r.origen,
      destino: u.r.destino,
      puntos: simplificar(puntos),
    };
  });

  return { ancho, alto, columnas, tarjetas, conexiones };
}

/** Quita puntos repetidos o alineados para que el trazo no tenga tramos de longitud cero. */
function simplificar(puntos: Punto[]) {
  const sinRepetir: Punto[] = [];
  for (const p of puntos) {
    const previo = sinRepetir.at(-1);
    if (!previo || previo.x !== p.x || previo.y !== p.y) sinRepetir.push(p);
  }
  const resultado: Punto[] = [];
  sinRepetir.forEach((p, i) => {
    const a = resultado.at(-1);
    const b = sinRepetir[i + 1];
    const alineado = a && b && ((a.x === p.x && p.x === b.x) || (a.y === p.y && p.y === b.y));
    if (!alineado) resultado.push(p);
  });
  return resultado;
}

/** Ruta SVG con esquinas suavemente redondeadas. */
export function trazo(puntos: Punto[], radio = 6) {
  const [primero, ...resto] = puntos;
  if (!primero) return '';
  let d = `M ${primero.x} ${primero.y}`;
  let a = primero;
  resto.forEach((p, i) => {
    const b = resto[i + 1];
    if (!b) {
      d += ` L ${p.x} ${p.y}`;
      return;
    }
    const r = Math.min(
      radio,
      Math.hypot(p.x - a.x, p.y - a.y) / 2,
      Math.hypot(b.x - p.x, b.y - p.y) / 2,
    );
    const entrada = acercar(p, a, r);
    const salida = acercar(p, b, r);
    d += ` L ${entrada.x} ${entrada.y} Q ${p.x} ${p.y} ${salida.x} ${salida.y}`;
    a = p;
  });
  return d;
}

function acercar(desde: Punto, hacia: Punto, distancia: number): Punto {
  const largo = Math.hypot(hacia.x - desde.x, hacia.y - desde.y) || 1;
  return {
    x: desde.x + ((hacia.x - desde.x) * distancia) / largo,
    y: desde.y + ((hacia.y - desde.y) * distancia) / largo,
  };
}
