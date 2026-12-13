import type {
  Autoridad,
  ClaseFechas,
  DocumentoReconocido,
  EstadoTemporada,
  MateriaSolicitada,
  SituacionRequisito,
  SituacionSolicitud,
} from '../../api/solicitudes.ts';
import type { Tono } from '../comunes.tsx';

type Texto = { texto: string; tono: Tono };

/** Situación deducida del último hecho registrado. */
export const SITUACION: Record<SituacionSolicitud, Texto> = {
  RECIBIDA: { texto: 'Recibida', tono: 'info' },
  EN_REVISION: { texto: 'En revisión', tono: 'info' },
  OBSERVADA: { texto: 'Observada', tono: 'aviso' },
  APROBADA: { texto: 'Aprobada', tono: 'exito' },
  RECHAZADA: { texto: 'Rechazada', tono: 'error' },
  FINALIZADA: { texto: 'Finalizada', tono: 'neutra' },
  ANULADA: { texto: 'Anulada', tono: 'apagada' },
};

export const ESTADO_TEMPORADA: Record<EstadoTemporada, Texto> = {
  ABIERTA: { texto: 'Abierta', tono: 'exito' },
  PROXIMA: { texto: 'Próxima', tono: 'info' },
  CERRADA: { texto: 'Cerrada', tono: 'neutra' },
};

export const CLASE_FECHAS: Record<ClaseFechas, string> = {
  APERTURA: 'Apertura',
  AMPLIACION: 'Ampliación del plazo',
  CORRECCION: 'Corrección de un error',
};

export const DOCUMENTO_LEIDO: Record<DocumentoReconocido, string> = {
  CARTA: 'Carta de solicitud',
  BOLETA: 'Boleta de inscripción',
  MALLA: 'Malla curricular',
  HISTORICO: 'Histórico académico',
  CARNET: 'Carnet de identidad',
  OTRO: 'Documento sin identificar',
};

export const REQUISITO: Record<SituacionRequisito, Texto> = {
  CUMPLE: { texto: 'Cumple', tono: 'exito' },
  FALTA: { texto: 'Falta', tono: 'aviso' },
  NO_APLICA: { texto: 'No aplica', tono: 'neutra' },
};

export const AUTORIDAD: Record<Autoridad, string> = {
  DIRECTOR: 'Director de Carrera',
  DECANO: 'Decano',
  VICEDECANO: 'Vicedecano',
};

export const textoFaltantes = (n: number) =>
  n === 1 ? 'Falta 1 requisito' : `Faltan ${n} requisitos`;

/** "INF-110 (SA), MAT-101"; `—` si no hay materias. */
export function listaMaterias(materias: MateriaSolicitada[]): string {
  return materias.map((m) => (m.grupo ? `${m.materia} (${m.grupo})` : m.materia)).join(', ') || '—';
}

export interface MateriaEscrita {
  materia: string;
  grupo: string;
}

/** Materias escritas (sin filas vacías), como las recibe la API. */
export const materiasLlenas = (materias: MateriaEscrita[]) =>
  materias
    .filter((m) => m.materia.trim())
    .map((m) => ({
      materia: m.materia.trim(),
      ...(m.grupo.trim() ? { grupo: m.grupo.trim() } : {}),
    }));

/** Claves de los listados, para volver a ellos con sus filtros. */
export const LISTA_SOLICITUDES = 'solicitudes';
export const LISTA_TEMPORADAS = 'solicitudes-temporadas';
export const listaDeTemporada = (id: number) => `solicitudes-temporada-${id}`;

/** Fecha de hoy (aaaa-mm-dd) según el reloj del equipo. */
export function hoy(): string {
  const d = new Date();
  const dos = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${dos(d.getMonth() + 1)}-${dos(d.getDate())}`;
}
