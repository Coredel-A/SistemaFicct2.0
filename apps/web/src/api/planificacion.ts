/** Contratos comunes de los planes: mesas, cursos de verano y oferta (Incremento 4). */

/** EN_CURSO y CERRADO solo aplican a la oferta (definición del 2026-12-11). */
export type EstadoPlan =
  'BORRADOR' | 'EN_ESPERA' | 'ACEPTADO' | 'OBSERVADO' | 'RECHAZADO' | 'EN_CURSO' | 'CERRADO';

export const ETIQUETA_ESTADO_PLAN: Record<EstadoPlan, string> = {
  BORRADOR: 'Borrador',
  EN_ESPERA: 'En espera de aprobación',
  ACEPTADO: 'Aceptado',
  OBSERVADO: 'Observado',
  RECHAZADO: 'Rechazado',
  EN_CURSO: 'En curso',
  CERRADO: 'Cerrado',
};

export interface Persona {
  id: number;
  nombreCompleto: string;
}

export interface DocumentoPdf {
  id: number;
  nombre: string;
  tamanoBytes: number;
}

export interface CambioEstadoPlan {
  estado: EstadoPlan;
  observacion: string | null;
  documento: DocumentoPdf | null;
  registradoEn: string;
  registradoPor: Persona;
}

export interface NuevoEstadoPlan {
  estado: EstadoPlan;
  observacion: string | null;
}

/** Cuerpo multipart con la parte JSON `datos` y, si se indica, el archivo `documento`. */
export function multipart(datos: unknown, documento?: File): FormData {
  const cuerpo = new FormData();
  cuerpo.append('datos', new Blob([JSON.stringify(datos)], { type: 'application/json' }));
  if (documento) cuerpo.append('documento', documento);
  return cuerpo;
}
