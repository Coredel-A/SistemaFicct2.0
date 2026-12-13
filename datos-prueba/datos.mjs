// Copia y restaura los datos del sistema (base de datos y documentos) en DESARROLLO.
//
//   node datos-prueba/datos.mjs restaurar            deja el sistema con los datos de demostración
//   node datos-prueba/datos.mjs restaurar CARPETA    lo deja como en una copia hecha con «respaldar»
//   node datos-prueba/datos.mjs respaldar            guarda el estado actual en respaldos/FECHA
//   node datos-prueba/datos.mjs bases                muestra las bases guardadas
//   node datos-prueba/datos.mjs usar BASE            vuelve a una base guardada
//
// Se ejecuta desde la raíz, con PostgreSQL en marcha (docker compose up -d) y la API detenida.
// Nunca borra: la base que había queda guardada con otro nombre y sus documentos no se tocan.
// Explicación completa en datos-prueba/README.md. No usar en producción.

import { execFileSync } from 'node:child_process';
import { randomInt } from 'node:crypto';
import { cpSync, existsSync, mkdirSync, readdirSync, readFileSync, writeFileSync } from 'node:fs';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const CARPETA = dirname(fileURLToPath(import.meta.url));
const RAIZ = join(CARPETA, '..');
const DEMO = join(CARPETA, 'demo');
const ALMACEN = process.env.FICCT_ALMACENAMIENTO_DIRECTORIO ?? join(RAIZ, 'storage', 'documentos');
const CONTENEDOR = process.env.FICCT_CONTENEDOR ?? 'sistema-ficct-postgres-1';
/** Las cuentas de la demostración se guardan sin contraseña: se asigna al restaurar. */
const SIN_CONTRASENA = 'SIN_CONTRASENA';

function contenedor(orden, entrada, variables = {}) {
  const entorno = Object.entries(variables).flatMap(([k, v]) => ['-e', `${k}=${v}`]);
  return execFileSync('docker', ['exec', '-i', ...entorno, CONTENEDOR, 'sh', '-c', orden], {
    input: entrada,
    encoding: 'utf8',
    maxBuffer: 2 ** 30,
    stdio: ['pipe', 'pipe', 'inherit'],
  }).trim();
}
const PSQL = 'psql -q -v ON_ERROR_STOP=1 -At -U "$POSTGRES_USER"';
const sql = (base, texto) => contenedor(`${PSQL} -d "$BASE"`, texto, { BASE: base });
const admin = (texto) => sql('postgres', texto);
const base = () => contenedor('echo "$POSTGRES_DB"');

const dos = (n) => String(n).padStart(2, '0');
function fecha() {
  const d = new Date();
  return `${d.getFullYear()}${dos(d.getMonth() + 1)}${dos(d.getDate())}_${dos(d.getHours())}${dos(d.getMinutes())}${dos(d.getSeconds())}`;
}

function exigirApiDetenida(nombre) {
  const abiertas = admin(`SELECT count(*) FROM pg_stat_activity WHERE datname = '${nombre}';`);
  if (abiertas !== '0') {
    throw new Error(
      'Detenga la API (y cualquier programa conectado a la base) e intente de nuevo.',
    );
  }
}

/** Guarda la base actual con otro nombre. Devuelve ese nombre, o nada si no había base. */
function apartar(nombre) {
  if (!admin(`SELECT 1 FROM pg_database WHERE datname = '${nombre}';`)) return undefined;
  exigirApiDetenida(nombre);
  const guardada = `${nombre}_${fecha()}`;
  admin(`ALTER DATABASE "${nombre}" RENAME TO "${guardada}";`);
  return guardada;
}

/** Rutas de los documentos que la base menciona. */
function documentos(nombre) {
  const tablas = sql(
    nombre,
    `SELECT table_name FROM information_schema.columns
     WHERE table_schema = 'public' AND column_name = 'clave_almacenamiento';`,
  ).split(/\s+/);
  return sql(
    nombre,
    `${tablas.map((t) => `SELECT clave_almacenamiento FROM ${t}`).join(' UNION ')};`,
  )
    .split(/\s+/)
    .filter(Boolean);
}

function respaldar() {
  const nombre = base();
  const destino = join(RAIZ, 'respaldos', fecha());
  mkdirSync(join(destino, 'documentos'), { recursive: true });
  writeFileSync(
    join(destino, 'base.sql'),
    contenedor('pg_dump --no-owner --no-privileges -U "$POSTGRES_USER" "$POSTGRES_DB"') + '\n',
  );
  const claves = documentos(nombre);
  const faltan = claves.filter((c) => !existsSync(join(ALMACEN, c)));
  for (const c of claves) {
    if (!faltan.includes(c)) cpSync(join(ALMACEN, c), join(destino, 'documentos', c));
  }
  console.log(`Copia guardada en ${destino} (${claves.length - faltan.length} documentos).`);
  if (faltan.length) console.log(`Atención: ${faltan.length} documentos no están en el almacén.`);
}

/** Contraseña al azar, fácil de dictar y de 12 caracteres o más. */
function contrasenaNueva() {
  const letras = 'abcdefghjkmnpqrstuvwxyz';
  const grupo = () => Array.from({ length: 4 }, () => letras[randomInt(letras.length)]).join('');
  return `${grupo()}-${grupo()}-${grupo()}-${randomInt(10, 100)}`;
}

function restaurar(carpeta) {
  const origen = carpeta ? resolve(carpeta) : DEMO;
  const archivo = join(origen, 'base.sql');
  if (!existsSync(archivo)) throw new Error(`No existe ${archivo}.`);
  const contrasena = process.env.DEMO_CONTRASENA ?? contrasenaNueva();
  if (contrasena.length < 12) throw new Error('La contraseña debe tener al menos 12 caracteres.');

  const nombre = base();
  const anterior = apartar(nombre);
  let sinContrasena;
  try {
    admin(`CREATE DATABASE "${nombre}";`);
    sql(nombre, readFileSync(archivo, 'utf8'));
    const cuentas = `hash_contrasena = '${SIN_CONTRASENA}'`;
    sinContrasena = sql(
      nombre,
      `SELECT nombre_usuario FROM usuarios WHERE ${cuentas} AND activo ORDER BY id;`,
    );
    if (sinContrasena) {
      sql(
        nombre,
        `BEGIN;
         CREATE EXTENSION pgcrypto;
         UPDATE usuarios SET hash_contrasena =
           '{bcrypt}' || crypt('${contrasena.replaceAll("'", "''")}', gen_salt('bf', 12))
         WHERE ${cuentas};
         DROP EXTENSION pgcrypto;
         COMMIT;`,
      );
    }
    for (const d of readdirSync(join(origen, 'documentos'))) {
      cpSync(join(origen, 'documentos', d), join(ALMACEN, d), { recursive: true });
    }
    const faltan = documentos(nombre).filter((c) => !existsSync(join(ALMACEN, c)));
    if (faltan.length) console.log(`Atención: faltan ${faltan.length} documentos en la copia.`);
  } catch (e) {
    admin(`DROP DATABASE IF EXISTS "${nombre}";`);
    if (anterior) admin(`ALTER DATABASE "${anterior}" RENAME TO "${nombre}";`);
    throw new Error(`No se pudo restaurar; la base quedó como estaba. ${e.message}`, { cause: e });
  }
  console.log(`Datos restaurados en «${nombre}».`);
  if (anterior) console.log(`La base anterior quedó guardada como «${anterior}».`);
  if (sinContrasena) {
    console.log(`Cuentas: ${sinContrasena.split(/\s+/).join(', ')}`);
    console.log(`Contraseña de todas: ${contrasena}`);
  }
}

function bases() {
  const nombre = base();
  console.log(
    admin(
      `SELECT datname || CASE WHEN datname = '${nombre}' THEN '  (en uso)' ELSE '' END
       FROM pg_database WHERE datname = '${nombre}' OR datname ~ '^${nombre}_[0-9_]+$' ORDER BY 1;`,
    ),
  );
}

function usar(guardada) {
  const nombre = base();
  if (!new RegExp(`^${nombre}_[0-9_]+$`).test(guardada ?? '')) {
    throw new Error(
      'Indique una de las bases guardadas. Véalas con: node datos-prueba/datos.mjs bases',
    );
  }
  if (!admin(`SELECT 1 FROM pg_database WHERE datname = '${guardada}';`)) {
    throw new Error(`No existe la base «${guardada}».`);
  }
  exigirApiDetenida(guardada);
  const anterior = apartar(nombre);
  admin(`ALTER DATABASE "${guardada}" RENAME TO "${nombre}";`);
  console.log(`En uso la base «${guardada}». La que había quedó guardada como «${anterior}».`);
}

const accion = { restaurar, respaldar, bases, usar }[process.argv[2]];
if (!accion) {
  console.error(
    'Uso: node datos-prueba/datos.mjs restaurar [CARPETA] | respaldar | bases | usar BASE',
  );
  process.exit(1);
}
try {
  accion(process.argv[3]);
} catch (e) {
  console.error(e.message);
  process.exit(1);
}
