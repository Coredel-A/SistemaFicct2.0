import { solicitar } from './cliente.ts';
import { conPagina, type Pagina } from './paginacion.ts';
import { multipart, type DocumentoPdf, type Persona } from './planificacion.ts';

/** Contratos de /api/coberturas: interinatos, suplencias y años sabáticos (MOD-09). */

export type TipoCobertura = 'INTERINATO' | 'SUPLENCIA' | 'ANIO_SABATICO';
export type EstadoCobertura = 'POR_CUBRIR' | 'PROPUESTO' | 'DESIGNADO' | 'FINALIZADO';

export const ETIQUETA_TIPO_COBERTURA: Record<TipoCobertura, string> = {
  INTERINATO: 'Interinato',
  SUPLENCIA: 'Suplencia por licencia',
  ANIO_SABATICO: 'Año sabático',
};

export const ETIQUETA_ESTADO_COBERTURA: Record<EstadoCobertura, string> = {
  POR_CUBRIR: 'Por cubrir',
  PROPUESTO: 'Propuesto',
  DESIGNADO: 'Designado',
  FINALIZADO: 'Finalizado',
};

export interface Cobertura {
  id: number;
  tipo: TipoCobertura;
  estado: EstadoCobertura;
  grupo: {
    id: number;
    ofertaId: number;
    carreraCodigo: string;
    periodo: string;
    ofertaNumero: number;
    materiaSigla: string;
    materiaNombre: string;
    codigo: string;
  };
  docenteAusente: Persona | null;
  reemplazo: Persona | null;
  desde: string;
  hasta: string | null;
  nota: string | null;
  registradoEn: string;
  registradoPor: Persona;
  advertencias: { tipo: string; mensaje: string }[];
}

export interface DetalleCobertura {
  cobertura: Cobertura;
  cambios: {
    estado: EstadoCobertura;
    reemplazo: Persona | null;
    observacion: string | null;
    documento: DocumentoPdf | null;
    registradoEn: string;
    registradoPor: Persona;
  }[];
  aviso: string;
}

export interface NuevaCobertura {
  tipo: TipoCobertura;
  grupoId: number;
  docenteAusenteId: number | null;
  desde: string;
  hasta: string | null;
  nota: string | null;
}

export interface NuevoEstadoCobertura {
  estado: EstadoCobertura;
  reemplazoId: number | null;
  observacion: string | null;
}

export function listarCoberturas(
  estado: EstadoCobertura | undefined,
  pagina: number,
): Promise<Pagina<Cobertura>> {
  const p = conPagina(new URLSearchParams(), pagina);
  if (estado) p.set('estado', estado);
  return solicitar<Pagina<Cobertura>>(`/api/coberturas?${p.toString()}`);
}

export function obtenerCobertura(id: number): Promise<DetalleCobertura> {
  return solicitar<DetalleCobertura>(`/api/coberturas/${id}`);
}

export function registrarCobertura(datos: NuevaCobertura): Promise<DetalleCobertura> {
  return solicitar<DetalleCobertura>('/api/coberturas', { metodo: 'POST', cuerpo: datos });
}

export function cambiarEstadoCobertura(
  id: number,
  datos: NuevoEstadoCobertura,
  documento?: File,
): Promise<DetalleCobertura> {
  return solicitar<DetalleCobertura>(`/api/coberturas/${id}/estado`, {
    metodo: 'POST',
    cuerpo: multipart(datos, documento),
  });
}

export function rutaDocumentoCobertura(id: number, documentoId: number): string {
  return `/api/coberturas/${id}/documentos/${documentoId}`;
}
