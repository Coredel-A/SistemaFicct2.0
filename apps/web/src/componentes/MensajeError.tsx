import type { ErrorMostrado } from './useManejoErrores.ts';

/** Mensaje de error de la API con sus detalles, anunciado a lectores de pantalla. */
export default function MensajeError({ error }: Readonly<{ error?: ErrorMostrado }>) {
  if (!error) return null;
  return (
    <div role="alert" className="mensaje mensaje--error">
      <p>{error.mensaje}</p>
      {error.detalles.length > 0 && (
        <ul>
          {error.detalles.map((d) => (
            <li key={d}>{d}</li>
          ))}
        </ul>
      )}
    </div>
  );
}
