import { useState, type FormEvent, type ReactNode } from 'react';
import { iniciarSesion, type Sesion } from '../api/autenticacion.ts';
import { ErrorApi } from '../api/cliente.ts';

interface Props {
  aviso?: string;
  /** Indicador del estado de la API central. */
  estadoApi: ReactNode;
  onSesionIniciada: (sesion: Sesion) => void;
}

/** Inicio de sesión de las cuentas internas (CU-01). No hay autorregistro. */
export default function InicioSesion({ aviso, estadoApi, onSesionIniciada }: Readonly<Props>) {
  const [nombreUsuario, setNombreUsuario] = useState('');
  const [contrasena, setContrasena] = useState('');
  const [error, setError] = useState<string>();
  const [enviando, setEnviando] = useState(false);

  async function enviar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault();
    setError(undefined);
    setEnviando(true);
    try {
      const sesion = await iniciarSesion(nombreUsuario.trim(), contrasena);
      setContrasena('');
      onSesionIniciada(sesion);
    } catch (e) {
      setError(e instanceof ErrorApi ? e.message : 'No se pudo iniciar sesión.');
      setContrasena('');
    } finally {
      setEnviando(false);
    }
  }

  return (
    <section aria-labelledby="titulo-inicio" className="tarjeta tarjeta--acceso">
      <h1 id="titulo-inicio" className="tarjeta__titulo">
        Iniciar sesión
      </h1>
      <p className="tarjeta__subtitulo">
        Sistema de gestión administrativa, documental y académica
      </p>

      {aviso && (
        <p role="status" className="mensaje mensaje--aviso">
          {aviso}
        </p>
      )}

      <form
        onSubmit={enviar}
        aria-label="Inicio de sesión"
        aria-busy={enviando}
        className="formulario"
      >
        <div className="campo">
          <label htmlFor="nombre-usuario">Nombre de usuario</label>
          <input
            id="nombre-usuario"
            name="nombreUsuario"
            autoComplete="username"
            autoCapitalize="none"
            spellCheck={false}
            required
            value={nombreUsuario}
            onChange={(e) => setNombreUsuario(e.target.value)}
          />
        </div>
        <div className="campo">
          <label htmlFor="contrasena">Contraseña</label>
          <input
            id="contrasena"
            name="contrasena"
            type="password"
            autoComplete="current-password"
            required
            value={contrasena}
            onChange={(e) => setContrasena(e.target.value)}
          />
        </div>
        {error && (
          <p role="alert" className="mensaje mensaje--error">
            {error}
          </p>
        )}
        <button type="submit" className="boton boton--primario boton--bloque" disabled={enviando}>
          {enviando && <span className="indicador-carga" aria-hidden="true" />}
          {enviando ? 'Ingresando…' : 'Ingresar'}
        </button>
      </form>

      <p className="nota">
        Las cuentas las crea Dirección. Si olvidó su contraseña, comuníquese con Dirección.
      </p>
      <div className="tarjeta__pie">{estadoApi}</div>
    </section>
  );
}
