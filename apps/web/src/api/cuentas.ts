import type { Perfil } from './autenticacion.ts';
import { solicitar } from './cliente.ts';

export interface Cuenta {
  id: number;
  nombreUsuario: string;
  nombreCompleto: string;
  perfil: Perfil;
  perfilDescripcion: string;
  activo: boolean;
  creadoEn: string;
  desactivadoEn: string | null;
}

/** Perfiles que el Director puede asignar (la cuenta Director se crea con el arranque). */
export const PERFILES_ASIGNABLES: { valor: Perfil; etiqueta: string }[] = [
  { valor: 'COORDINACION', etiqueta: 'Coordinación Académica' },
  { valor: 'SECRETARIA', etiqueta: 'Secretaría/Auxiliar' },
];

export interface NuevaCuenta {
  nombreUsuario: string;
  nombreCompleto: string;
  perfil: Perfil;
  contrasenaInicial: string;
}

export function listarCuentas(): Promise<Cuenta[]> {
  return solicitar<Cuenta[]>('/api/cuentas');
}

export function crearCuenta(datos: NuevaCuenta): Promise<Cuenta> {
  return solicitar<Cuenta>('/api/cuentas', { metodo: 'POST', cuerpo: datos });
}

export function desactivarCuenta(id: number): Promise<Cuenta> {
  return solicitar<Cuenta>(`/api/cuentas/${id}/desactivacion`, { metodo: 'POST' });
}
