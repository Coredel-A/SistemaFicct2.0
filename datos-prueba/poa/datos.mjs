// Carga o quita los datos ficticios del módulo POA en la base de datos de DESARROLLO.
//
//   node datos-prueba/poa/datos.mjs cargar   agrega las gestiones 2022 a 2026 con sus documentos
//   node datos-prueba/poa/datos.mjs quitar   borra solo lo que agregó este programa
//
// Se ejecuta desde la raíz del proyecto, con la base de datos en marcha (docker compose up -d).
// Las tablas del POA son de solo inserción: «quitar» suspende esa protección dentro de una sola
// transacción y únicamente para las gestiones marcadas como datos de prueba. No usar en producción.

import { execFileSync } from 'node:child_process';
import { createHash, randomUUID } from 'node:crypto';
import { copyFileSync, mkdirSync, readFileSync, rmSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const CARPETA = dirname(fileURLToPath(import.meta.url));
const RAIZ = join(CARPETA, '..', '..');
const ALMACEN = process.env.FICCT_ALMACENAMIENTO_DIRECTORIO ?? join(RAIZ, 'storage', 'documentos');
const CONTENEDOR = process.env.POA_CONTENEDOR ?? 'sistema-ficct-postgres-1';
const MARCA = 'DATOS DE PRUEBA: POA ficticio.';
const GESTIONES = ['2022', '2023', '2024', '2025', '2026'];

function sql(texto) {
  return execFileSync(
    'docker',
    [
      'exec',
      '-i',
      CONTENEDOR,
      'sh',
      '-c',
      'psql -q -v ON_ERROR_STOP=1 -At -U "${POSTGRES_USER:-postgres}" -d "$POSTGRES_DB"',
    ],
    { input: texto, encoding: 'utf8', stdio: ['pipe', 'pipe', 'inherit'] },
  ).trim();
}

const t = (v) => (v === null || v === undefined ? 'NULL' : `'${String(v).replaceAll("'", "''")}'`);

function cargar() {
  const { gestiones, partidas } = JSON.parse(readFileSync(join(CARPETA, 'poa.json'), 'utf8'));
  const ocupadas = sql(`SELECT anio FROM poa_gestion WHERE anio IN (${GESTIONES}) ORDER BY anio;`);
  if (ocupadas) {
    throw new Error(`Ya hay un POA registrado para: ${ocupadas.split(/\s+/).join(', ')}.`);
  }
  const director = sql(
    "SELECT id FROM usuarios WHERE perfil = 'DIRECTOR' AND activo ORDER BY id LIMIT 1;",
  );
  if (!director) throw new Error('No hay una cuenta activa de Director.');

  const archivos = [];
  const ordenes = [];
  for (const anio of GESTIONES) {
    const actividades = gestiones[anio];
    const total = actividades.reduce((s, a) => s + a[5], 0);
    const fecha = `${anio}-02-15T14:00:00Z`;
    ordenes.push(
      `INSERT INTO poa_gestion (anio, presupuesto_total, observacion, registrado_en, registrado_por_id)`,
      `VALUES (${anio}, ${total}, ${t(MARCA)}, '${fecha}', ${director});`,
    );
    const g = `(SELECT id FROM poa_gestion WHERE anio = ${anio})`;
    // 2023 solo tiene el firmado y 2024 solo el digital, para ver ambos escenarios.
    const tipos = { 2023: ['firmado'], 2024: ['digital'] }[anio] ?? ['firmado', 'digital'];
    for (const tipo of tipos) {
      const origen = join(CARPETA, 'documentos', `poa-${anio}-${tipo}.pdf`);
      const contenido = readFileSync(origen);
      const id = randomUUID();
      const clave = `${id.slice(0, 2)}/${id}`;
      archivos.push([origen, clave]);
      ordenes.push(
        `WITH d AS (INSERT INTO planificacion_documento (nombre_original, tamano_bytes, sha256,`,
        `  clave_almacenamiento, registrado_en, registrado_por_id) VALUES ('poa-${anio}-${tipo}.pdf',`,
        `  ${contenido.length}, '${createHash('sha256').update(contenido).digest('hex')}', '${clave}',`,
        `  '${fecha}', ${director}) RETURNING id)`,
        `INSERT INTO poa_documento (gestion_id, tipo, documento_id, registrado_en, registrado_por_id)`,
        `SELECT ${g}, '${tipo.toUpperCase()}', id, '${fecha}', ${director} FROM d;`,
      );
    }
    actividades.forEach((a, i) => {
      const [codigo, descripcion, indicador, meta, responsable, presupuesto] = a;
      const [avance, ejecutado, estado] = a.slice(6);
      ordenes.push(
        `INSERT INTO poa_actividad (gestion_id, orden, codigo, descripcion, indicador, meta,`,
        `  responsable, presupuesto_asignado) VALUES (${g}, ${i + 1}, ${t(codigo)}, ${t(descripcion)},`,
        `  ${t(indicador)}, ${t(meta)}, ${t(responsable)}, ${presupuesto});`,
      );
      if (avance === null || avance === undefined) return;
      const actividad = `(SELECT id FROM poa_actividad WHERE gestion_id = ${g} AND orden = ${i + 1})`;
      const cortes = [
        [`${anio}-06-30`, Math.round(avance / 2), Math.round(ejecutado * 0.4), 'EN_CURSO'],
        [`${anio}-${anio === '2026' ? '11-30' : '12-15'}`, avance, ejecutado, estado],
      ];
      for (const [corte, porcentaje, monto, situacion] of cortes) {
        ordenes.push(
          `INSERT INTO poa_avance (actividad_id, fecha_corte, porcentaje_avance, monto_ejecutado,`,
          `  estado, registrado_en, registrado_por_id) VALUES (${actividad}, '${corte}', ${porcentaje},`,
          `  ${monto}, '${situacion}', '${corte}T20:00:00Z', ${director});`,
        );
      }
    });
    partidas[anio].forEach(([codigo, descripcion, monto], i) =>
      ordenes.push(
        `INSERT INTO poa_partida (gestion_id, orden, codigo, descripcion, monto)`,
        `VALUES (${g}, ${i + 1}, ${t(codigo)}, ${t(descripcion)}, ${monto});`,
      ),
    );
  }
  for (const [origen, clave] of archivos) {
    const destino = join(ALMACEN, clave);
    mkdirSync(dirname(destino), { recursive: true });
    copyFileSync(origen, destino);
  }
  try {
    sql(`BEGIN;\n${ordenes.join('\n')}\nCOMMIT;`);
  } catch (e) {
    for (const [, clave] of archivos) rmSync(join(ALMACEN, clave), { force: true });
    throw e;
  }
  console.log(`Cargadas ${GESTIONES.length} gestiones ficticias y ${archivos.length} documentos.`);
}

function quitar() {
  const tablas = [
    'poa_avance',
    'poa_actividad',
    'poa_partida',
    'poa_documento',
    'poa_gestion',
    'planificacion_documento',
  ];
  const claves = sql(`
BEGIN;
CREATE TEMP TABLE g ON COMMIT DROP AS SELECT id FROM poa_gestion WHERE observacion = ${t(MARCA)};
CREATE TEMP TABLE a ON COMMIT DROP AS
  SELECT id FROM poa_actividad WHERE gestion_id IN (SELECT id FROM g);
CREATE TEMP TABLE d ON COMMIT DROP AS
  SELECT documento_id AS id FROM poa_documento WHERE gestion_id IN (SELECT id FROM g)
  UNION SELECT documento_id FROM poa_avance
  WHERE actividad_id IN (SELECT id FROM a) AND documento_id IS NOT NULL;
${tablas.map((x) => `ALTER TABLE ${x} DISABLE TRIGGER USER;`).join('\n')}
DELETE FROM poa_avance WHERE actividad_id IN (SELECT id FROM a);
DELETE FROM poa_actividad WHERE id IN (SELECT id FROM a);
DELETE FROM poa_partida WHERE gestion_id IN (SELECT id FROM g);
DELETE FROM poa_documento WHERE gestion_id IN (SELECT id FROM g);
DELETE FROM poa_gestion WHERE id IN (SELECT id FROM g);
DELETE FROM planificacion_documento WHERE id IN (SELECT id FROM d) RETURNING clave_almacenamiento;
${tablas.map((x) => `ALTER TABLE ${x} ENABLE TRIGGER USER;`).join('\n')}
COMMIT;`)
    .split(/\s+/)
    .filter((c) => /^[0-9a-f]{2}\/[0-9a-f-]{36}$/.test(c));
  for (const clave of claves) rmSync(join(ALMACEN, clave), { force: true });
  console.log(`Quitados los datos de prueba del POA y ${claves.length} documentos.`);
}

const accion = { cargar, quitar }[process.argv[2]];
if (!accion) {
  console.error('Uso: node datos-prueba/poa/datos.mjs cargar | quitar');
  process.exit(1);
}
try {
  accion();
} catch (e) {
  console.error(e.message);
  process.exit(1);
}
