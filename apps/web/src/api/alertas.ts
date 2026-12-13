import { solicitar } from './cliente.ts';
import type { Persona } from './planificacion.ts';

/** Contratos de /api/alertas (Incremento 7, MOD-15; RF-08, RF-29; CU-28). */

export type Regla = 'SEGUIMIENTO_VENCIDO' | 'SOLICITUDES_SIN_RESULTADO' | 'CAPACIDAD_SOBRE_LIMITE';
export type EstadoAlerta = 'PENDIENTE' | 'ATENDIDA';

export const ETIQUETA_ESTADO_ALERTA: Record<EstadoAlerta, string> = {
  PENDIENTE: 'Pendiente',
  ATENDIDA: 'Atendida',
};

export interface Atencion {
  estado: EstadoAlerta;
  nota: string;
  registradoEn: string;
  registradoPor: Persona;
}

export interface Alerta {
  regla: Regla;
  entidadId: number;
  /** Identifica el hecho que la causa: si cambia, es otra alerta. */
  condicion: string;
  titulo: string;
  motivo: string;
  factores: string[];
  fuente: string;
  periodo: string;
  /** Fecha del hecho. */
  desde: string;
  limitacion: string;
  estado: EstadoAlerta;
  puedeAtender: boolean;
  /** De la última a la primera. */
  atenciones: Atencion[];
}

export interface ReglaRevisada {
  regla: Regla;
  nombre: string;
  descripcion: string;
}

export interface RespuestaAlertas {
  calculadoEn: string;
  reglas: ReglaRevisada[];
  alertas: Alerta[];
  aviso: string;
}

/** Registro que la alerta señala. */
const RUTA: Record<Regla, string> = {
  SEGUIMIENTO_VENCIDO: '/correspondencia/',
  SOLICITUDES_SIN_RESULTADO: '/solicitudes/temporadas/',
  CAPACIDAD_SOBRE_LIMITE: '/oferta/',
};

export const rutaRegistro = (a: Alerta) => RUTA[a.regla] + a.entidadId;

export const claveAlerta = (a: Alerta) => `${a.regla}|${a.entidadId}|${a.condicion}`;

export function obtenerAlertas(): Promise<RespuestaAlertas> {
  return solicitar<RespuestaAlertas>('/api/alertas');
}

export function atenderAlerta(a: Alerta, estado: EstadoAlerta, nota: string): Promise<Alerta> {
  return solicitar<Alerta>('/api/alertas/atenciones', {
    metodo: 'POST',
    cuerpo: { regla: a.regla, entidadId: a.entidadId, condicion: a.condicion, estado, nota },
  });
}
