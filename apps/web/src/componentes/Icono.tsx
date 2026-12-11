/** Iconos de línea del sistema, decorativos: el texto que acompañan da el significado. */
const TRAZOS = {
  materia: 'M4 5a2 2 0 0 1 2-2h14v16H6a2 2 0 0 0-2 2zM4 19V5M20 19v2H6',
  grupo:
    'M9 11a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7zM2.5 20c0-3.6 2.9-6 6.5-6s6.5 2.4 6.5 6M16 4.5a3.5 3.5 0 0 1 0 6.3M18 14.5c2.200.9 3.5 2.900 3.5 5.500',
  docente:
    'M12 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM4.500 21c0-4 3.300-6.500 7.500-6.500s7.500 2.500 7.500 6.500',
  alerta: 'M12 3.500 22 20.500H2zM12 10v4.500M12 17.500v.1',
  horario: 'M4 5.500h16v15H4zM4 10h16M8.500 3v4.500M15.500 3v4.500',
  documento: 'M6 3h8l4.500 4.500V21H6zM14 3v4.500h4.500M9 13h6M9 17h6',
  cambios: 'M4 8h14l-4-4M20 16H6l4 4',
  buscar: 'M10.500 17a6.500 6.500 0 1 0 0-13 6.500 6.500 0 0 0 0 13zM15.500 15.500 21 21',
  editar: 'M4 20l1-4.500L16 4.500l3.500 3.500L8.500 19z',
  mas: 'M12 5v14M5 12h14',
  quitar: 'M4 7h16M9 7V4h6v3M6.500 7l1 14h9l1-14',
  cerrar: 'M6 6l12 12M18 6 6 18',
  volver: 'M14.500 5l-7 7 7 7',
  correcto: 'M4.500 12.500l5 5 10-11',
} as const;

export type NombreIcono = keyof typeof TRAZOS;

export default function Icono({ nombre }: Readonly<{ nombre: NombreIcono }>) {
  return (
    <svg className="icono" viewBox="0 0 24 24" aria-hidden="true" focusable="false">
      <path d={TRAZOS[nombre]} />
    </svg>
  );
}
