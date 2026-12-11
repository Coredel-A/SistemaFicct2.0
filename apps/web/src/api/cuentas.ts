import type { Perfil } from './autenticacion.ts';
import { solicitar } from './cliente.ts';
import { conPagina, type Pagina } from './paginacion.ts';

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

export function listarCuentas(pagina = 0): Promise<Pagina<Cuenta>> {
  const p = conPagina(new URLSearchParams(), pagina);
  return solicitar<Pagina<Cuenta>>(`/api/cuentas?${p.toString()}`);
}

export function crearCuenta(datos: NuevaCuenta): Promise<Cuenta> {
  return solicitar<Cuenta>('/api/cuentas', { metodo: 'POST', cuerpo: datos });
}

export function desactivarCuenta(id: number): Promise<Cuenta> {
  return solicitar<Cuenta>(`/api/cuentas/${id}/desactivacion`, { metodo: 'POST' });
}
