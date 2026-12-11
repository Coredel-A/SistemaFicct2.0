import type { ReactNode } from 'react';

/** Título y acción principal del área activa, sobre su búsqueda y su tabla. */
export function CabeceraArea({
  titulo,
  descripcion,
  accion,
}: Readonly<{ titulo: string; descripcion: ReactNode; accion?: ReactNode }>) {
  return (
    <div className="area-memoria__cabecera">
      <div>
        <h2>{titulo}</h2>
        <p className="nota">{descripcion}</p>
      </div>
      {accion}
    </div>
  );
}

/** Persona y momento de un registro, en dos líneas de una celda. */
export function CeldaEstudiante({
  nombre,
  registro,
}: Readonly<{ nombre: string | null; registro: string | null }>) {
  if (!nombre) return <>—</>;
  return (
    <>
      <span className="celda-principal">{nombre}</span>
      {registro && <span className="celda-secundaria">Registro {registro}</span>}
    </>
  );
}
