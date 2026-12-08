import { ErrorApi, solicitar } from './cliente.ts';

export type Perfil = 'DIRECTOR' | 'COORDINACION' | 'SECRETARIA';
export type Permiso =
  | 'CONSULTAR_SESION_PROPIA'
  | 'ADMINISTRAR_CUENTAS'
  | 'CONSULTAR_CORRESPONDENCIA'
  | 'REGISTRAR_CORRESPONDENCIA'
  | 'CORREGIR_CORRESPONDENCIA'
  | 'ANULAR_CORRESPONDENCIA';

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
