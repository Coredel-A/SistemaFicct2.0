import { ErrorApi } from '../../api/cliente.ts';
import {
  cargarAdjuntoSolicitud,
  type DocumentoReconocido,
  type LecturaDocumento,
} from '../../api/solicitudes.ts';
import type { ConfiguracionAdjuntos } from '../../api/correspondencia.ts';
import { motivoDe, problemaDeArchivo } from '../correspondencia/documento.ts';

/**
 * Sube los documentos uno por uno. Un fallo no detiene a los demás: se devuelve el motivo de cada
 * uno. Solo se lanza si la sesión terminó.
 */
export async function subirDocumentos(solicitudId: number, archivos: File[]): Promise<string[]> {
  const fallos: string[] = [];
  for (const archivo of archivos) {
    try {
      await cargarAdjuntoSolicitud(solicitudId, archivo);
    } catch (e) {
      if (e instanceof ErrorApi && e.esSesionTerminada) throw e;
      fallos.push(`${archivo.name}: ${motivoDe(e)}`);
    }
  }
  return fallos;
}

/** Si dos documentos traen el mismo dato, vale el del primero de esta lista. */
const CONFIANZA: DocumentoReconocido[] = [
  'CARTA',
  'HISTORICO',
  'MALLA',
  'BOLETA',
  'CARNET',
  'OTRO',
];

/** Une lo leído de varios documentos del mismo estudiante. */
export function unirLecturas(lecturas: LecturaDocumento[]) {
  const orden = [...lecturas].sort(
    (a, b) => CONFIANZA.indexOf(a.documento) - CONFIANZA.indexOf(b.documento),
  );
  const primero = <T>(dato: (l: LecturaDocumento) => T | null) =>
    orden.map(dato).find((v) => v !== null) ?? null;
  return {
    estudianteNombre: primero((l) => l.estudianteNombre),
    estudianteRegistro: primero((l) => l.estudianteRegistro),
    ppa: primero((l) => l.ppa),
    descripcion: primero((l) => l.descripcion),
    materias: orden.find((l) => l.materias.length > 0)?.materias ?? [],
    /** Registros universitarios encontrados: si hay más de uno, puede haber papeles de otra persona. */
    registros: [...new Set(orden.map((l) => l.estudianteRegistro).filter((r) => r !== null))],
  };
}

/** Los documentos elegidos se pueden subir. */
export function documentosValidos(archivos: File[], configuracion: ConfiguracionAdjuntos) {
  return (
    archivos.every((a) => !problemaDeArchivo(a, configuracion)) &&
    archivos.reduce((suma, a) => suma + a.size, 0) <= configuracion.totalMaximoPorRegistroBytes
  );
}
