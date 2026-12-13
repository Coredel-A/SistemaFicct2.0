import { ErrorApi, solicitar } from './cliente.ts';

export type Perfil = 'DIRECTOR' | 'COORDINACION' | 'SECRETARIA';
export type Permiso =
  | 'CONSULTAR_SESION_PROPIA'
  | 'ADMINISTRAR_CUENTAS'
  | 'CONSULTAR_CORRESPONDENCIA'
  | 'REGISTRAR_CORRESPONDENCIA'
  | 'CORREGIR_CORRESPONDENCIA'
  | 'ANULAR_CORRESPONDENCIA'
  | 'CONSULTAR_SOLICITUDES'
  | 'REGISTRAR_SOLICITUDES'
  | 'CORREGIR_SOLICITUDES'
  | 'ANULAR_SOLICITUDES'
  | 'REGISTRAR_DETERMINACIONES'
  | 'REVISAR_SOLICITUDES'
  | 'ADMINISTRAR_TEMPORADAS'
  | 'ADMINISTRAR_CATALOGO_REQUISITOS'
  | 'CONFIGURAR_LIMITE_MATERIAS'
  | 'CONSULTAR_MALLA'
  | 'ADMINISTRAR_MALLA'
  | 'CONSULTAR_DOCENTES'
  | 'ADMINISTRAR_DOCENTES'
  | 'CONSULTAR_OFERTA'
  | 'REGISTRAR_OFERTA'
  | 'CONSULTAR_MESAS_Y_CURSOS'
  | 'REGISTRAR_MESAS_Y_CURSOS'
  | 'CONSULTAR_CARTAS_MESA'
  | 'REGISTRAR_CARTAS_MESA'
  | 'CONSULTAR_COBERTURA'
  | 'REGISTRAR_COBERTURA'
  | 'CONSULTAR_POSTULANTES'
  | 'REGISTRAR_POSTULANTES'
  | 'GESTIONAR_CV_POSTULANTES'
  | 'CORREGIR_OFERTA_EN_CURSO'
  | 'RECIBIR_POSTULACIONES'
  | 'CONSULTAR_POA'
  | 'VER_MONTOS_POA'
  | 'REGISTRAR_POA'
  | 'CONSULTAR_MEMORIA'
  | 'REGISTRAR_MEMORIA'
  | 'DAR_VISTO_BUENO_PASANTIAS'
  | 'PROCESAR_OCR'
  | 'REVISAR_OCR'
  | 'BUSCAR_DOCUMENTOS'
  | 'CONSULTAR_ALERTAS'
  | 'ATENDER_ALERTAS'
  | 'CONSULTAR_REPORTES'
  | 'EXPORTAR_REPORTES'
  | 'CONSULTAR_ESTIMACIONES';

export interface Sesion {
  id: number;
  nombreUsuario: string;
  nombreCompleto: string;
  perfil: Perfil;
  perfilDescripcion: string;
  /** Solo para mostrar u ocultar acciones: el backend vuelve a autorizar cada operación. */
  permisos: Permiso[];
  inactividadMaximaSegundos: number;
  expiraComoMaximoEn: string;
}

export function iniciarSesion(nombreUsuario: string, contrasena: string): Promise<Sesion> {
  return solicitar<Sesion>('/api/auth/login', {
    metodo: 'POST',
    cuerpo: { nombreUsuario, contrasena },
  });
}

/** Devuelve la sesión vigente o `null` si no hay sesión. */
export async function obtenerSesion(): Promise<Sesion | null> {
  try {
    return await solicitar<Sesion>('/api/auth/sesion');
  } catch (error) {
    if (error instanceof ErrorApi && error.esSesionTerminada) {
      return null;
    }
    throw error;
  }
}

export async function cerrarSesion(): Promise<void> {
  await solicitar<void>('/api/auth/logout', { metodo: 'POST' });
}

export function tienePermiso(sesion: Sesion, permiso: Permiso): boolean {
  return sesion.permisos.includes(permiso);
}
