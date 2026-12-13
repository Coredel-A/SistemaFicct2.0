import { ErrorApi } from '../../api/cliente.ts';
import { cargarAdjunto, type ConfiguracionAdjuntos } from '../../api/correspondencia.ts';
import { solicitarOcr, type ConfiguracionOcr } from '../../api/ocr.ts';
import { tamano } from '../../formato.ts';

const FORMATO_POR_EXTENSION: Record<string, string> = {
  pdf: 'PDF',
  jpg: 'JPEG',
  jpeg: 'JPEG',
  png: 'PNG',
  tif: 'TIFF',
  tiff: 'TIFF',
};

const extensionDe = (archivo: File) => archivo.name.split('.').pop()?.toLowerCase() ?? '';

/** Aviso previo a la carga; la validación real, por contenido, la hace la API. */
export function problemaDeArchivo(
  archivo: File,
  configuracion: ConfiguracionAdjuntos,
): string | undefined {
  if (!configuracion.extensiones.includes(extensionDe(archivo))) {
    return 'Formato no admitido. La API también lo rechazará.';
  }
  if (archivo.size > configuracion.tamanoMaximoBytes) {
    return `Supera el máximo de ${tamano(configuracion.tamanoMaximoBytes)} por archivo.`;
  }
  return undefined;
}

/** Si el formato es un escaneo o PDF del que se puede extraer texto (no hojas ni documentos). */
export function admiteTexto(archivo: File, ocr: ConfiguracionOcr): boolean {
  return ocr.formatos.includes(FORMATO_POR_EXTENSION[extensionDe(archivo)] ?? '');
}

/** Mensaje de un fallo que no debe deshacer lo ya guardado. */
export function motivoDe(e: unknown): string {
  return e instanceof ErrorApi ? e.message : 'Ocurrió un error inesperado.';
}

/**
 * Adjunta el documento y, si se pidió, solicita extraer su texto. Un fallo al adjuntar se lanza;
 * un fallo del OCR se devuelve como aviso, porque el documento ya quedó guardado (RNF-10).
 */
export async function adjuntarDocumento(
  correspondenciaId: number,
  archivo: File,
  extraerTexto: boolean,
): Promise<string | undefined> {
  const adjunto = await cargarAdjunto(correspondenciaId, archivo);
  if (!extraerTexto) return undefined;
  try {
    await solicitarOcr(correspondenciaId, adjunto.id);
    return undefined;
  } catch (e) {
    return `El documento se adjuntó, pero no se pudo pedir la extracción del texto: ${motivoDe(e)}`;
  }
}
