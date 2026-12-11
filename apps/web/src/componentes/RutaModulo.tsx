import type { ReactNode } from 'react';
import { BaseModulo } from './contextoModulo.ts';

/** Indica a un módulo en qué dirección está montado, para sus enlaces internos. */
export default function RutaModulo({
  base,
  children,
}: Readonly<{ base: string; children: ReactNode }>) {
  return <BaseModulo.Provider value={base}>{children}</BaseModulo.Provider>;
}
