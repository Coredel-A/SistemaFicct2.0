import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react';
import type { Perfil, Sesion } from '../api/autenticacion.ts';
import { ErrorApi } from '../api/cliente.ts';
import {
  crearCuenta,
  desactivarCuenta,
  listarCuentas,
  PERFILES_ASIGNABLES,
  type Cuenta,
} from '../api/cuentas.ts';

interface Props {
  sesion: Sesion;
  onSesionTerminada: (error: ErrorApi) => void;
}

const FORMULARIO_VACIO = {
  nombreUsuario: '',
  nombreCompleto: '',
  perfil: 'SECRETARIA' as Perfil,
  contrasenaInicial: '',
};

/**
 * Alta y desactivación de cuentas por el Director (CU-02). Solo se muestra con el permiso
 * ADMINISTRAR_CUENTAS; el backend rechaza igualmente a cualquier otro perfil.
 */
export default function AdministracionCuentas({ sesion, onSesionTerminada }: Readonly<Props>) {
  const [cuentas, setCuentas] = useState<Cuenta[]>();
  const [formulario, setFormulario] = useState(FORMULARIO_VACIO);
  const [error, setError] = useState<{ mensaje: string; detalles: string[] }>();
  const [confirmacion, setConfirmacion] = useState<string>();
  const [ocupado, setOcupado] = useState(false);
  const mensajes = useRef<HTMLDivElement>(null);

  // El resultado de crear/desactivar se muestra sobre la tabla; en pantallas angostas queda lejos
  // del botón pulsado, así que se lleva a la vista.
  useEffect(() => {
    if (error || confirmacion) {
      mensajes.current?.scrollIntoView?.({ block: 'nearest' });
    }
  }, [error, confirmacion]);

  const manejarError = useCallback(
    (e: unknown) => {
      if (e instanceof ErrorApi && e.esSesionTerminada) {
        onSesionTerminada(e);
        return;
      }
      if (e instanceof ErrorApi) {
        setError({ mensaje: e.message, detalles: e.detalles });
      } else {
        setError({ mensaje: 'Ocurrió un error inesperado.', detalles: [] });
      }
    },
    [onSesionTerminada],
  );

  const recargar = useCallback(async () => {
    try {
      setCuentas(await listarCuentas());
    } catch (e) {
      manejarError(e);
    }
  }, [manejarError]);

  useEffect(() => {
    let vigente = true;
    listarCuentas()
      .then((lista) => {
        if (vigente) setCuentas(lista);
      })
      .catch((e: unknown) => {
        if (vigente) {
          setCuentas([]);
          manejarError(e);
        }
      });
    return () => {
      vigente = false;
    };
  }, [manejarError]);

  async function crear(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault();
    setError(undefined);
    setConfirmacion(undefined);
    setOcupado(true);
    try {
      const cuenta = await crearCuenta(formulario);
      setFormulario(FORMULARIO_VACIO);
      setConfirmacion(
        `Cuenta "${cuenta.nombreUsuario}" creada. Comunique la contraseña inicial por un medio seguro.`,
      );
      await recargar();
    } catch (e) {
      manejarError(e);
    } finally {
      setOcupado(false);
    }
  }

  async function desactivar(cuenta: Cuenta) {
    if (
      !window.confirm(
        `¿Desactivar la cuenta "${cuenta.nombreUsuario}"? Se conservará su historial.`,
      )
    ) {
      return;
    }
    setError(undefined);
    setConfirmacion(undefined);
    setOcupado(true);
    try {
      await desactivarCuenta(cuenta.id);
      setConfirmacion(`Cuenta "${cuenta.nombreUsuario}" desactivada.`);
      await recargar();
    } catch (e) {
      manejarError(e);
    } finally {
      setOcupado(false);
    }
  }

  return (
    <section aria-labelledby="titulo-cuentas" className="cuentas">
      <div className="seccion__encabezado">
        <h2 id="titulo-cuentas">Administración de cuentas</h2>
        <p className="nota">
          Alta y desactivación de las cuentas de Coordinación Académica y Secretaría/Auxiliar. Las
          cuentas no se eliminan: al desactivarlas se conserva su historial.
        </p>
      </div>

      <div ref={mensajes} className="cuentas__mensajes">
        {confirmacion && (
          <p role="status" className="mensaje mensaje--exito">
            {confirmacion}
          </p>
        )}
        {error && (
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
        )}
      </div>

      <div className="cuentas__rejilla">
        <div className="tarjeta tarjeta--tabla">
          <section className="tabla-desplazable" aria-labelledby="titulo-tabla" tabIndex={0}>
            <table role="table">
              <caption id="titulo-tabla">Cuentas internas</caption>
              <thead role="rowgroup">
                <tr role="row">
                  <th scope="col" role="columnheader">
                    Usuario
                  </th>
                  <th scope="col" role="columnheader">
                    Nombre
                  </th>
                  <th scope="col" role="columnheader">
                    Perfil
                  </th>
                  <th scope="col" role="columnheader">
                    Estado
                  </th>
                  <th scope="col" role="columnheader">
                    <span className="solo-lector">Acciones</span>
                  </th>
                </tr>
              </thead>
              <tbody role="rowgroup">
                {(cuentas === undefined || cuentas.length === 0) && (
                  <tr role="row">
                    <td role="cell" colSpan={5} className="tabla__vacia">
                      {cuentas === undefined ? 'Cargando cuentas…' : 'No hay cuentas para mostrar.'}
                    </td>
                  </tr>
                )}
                {cuentas?.map((c) => (
                  <tr key={c.id} role="row">
                    <td role="cell" className="tabla__usuario">
                      {c.nombreUsuario}
                    </td>
                    <td role="cell">{c.nombreCompleto}</td>
                    <td role="cell">{c.perfilDescripcion}</td>
                    <td role="cell">
                      <span
                        className={`etiqueta ${c.activo ? 'etiqueta--activa' : 'etiqueta--inactiva'}`}
                      >
                        {c.activo ? 'Activa' : 'Desactivada'}
                      </span>
                    </td>
                    <td role="cell" className="tabla__acciones">
                      {c.activo && c.perfil !== 'DIRECTOR' && c.id !== sesion.id && (
                        <button
                          type="button"
                          className="boton boton--peligro boton--pequeno"
                          disabled={ocupado}
                          onClick={() => desactivar(c)}
                        >
                          Desactivar <span className="solo-lector">{c.nombreUsuario}</span>
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </section>
        </div>

        <div className="tarjeta">
          <h3 id="titulo-nueva">Nueva cuenta</h3>
          <form
            onSubmit={crear}
            aria-label="Nueva cuenta"
            aria-busy={ocupado}
            className="formulario"
          >
            <div className="campo">
              <label htmlFor="nueva-usuario">Nombre de usuario</label>
              <input
                id="nueva-usuario"
                required
                autoComplete="off"
                autoCapitalize="none"
                spellCheck={false}
                aria-describedby="ayuda-usuario"
                value={formulario.nombreUsuario}
                onChange={(e) => setFormulario({ ...formulario, nombreUsuario: e.target.value })}
              />
              <p id="ayuda-usuario" className="campo__ayuda">
                De 3 a 64 caracteres: letras sin acentos, números, punto, guion o guion bajo. Se
                guarda en minúsculas.
              </p>
            </div>
            <div className="campo">
              <label htmlFor="nueva-nombre">Nombre completo</label>
              <input
                id="nueva-nombre"
                required
                value={formulario.nombreCompleto}
                onChange={(e) => setFormulario({ ...formulario, nombreCompleto: e.target.value })}
              />
            </div>
            <div className="campo">
              <label htmlFor="nueva-perfil">Perfil</label>
              <select
                id="nueva-perfil"
                value={formulario.perfil}
                onChange={(e) => setFormulario({ ...formulario, perfil: e.target.value as Perfil })}
              >
                {PERFILES_ASIGNABLES.map((p) => (
                  <option key={p.valor} value={p.valor}>
                    {p.etiqueta}
                  </option>
                ))}
              </select>
            </div>
            <div className="campo">
              <label htmlFor="nueva-contrasena">Contraseña inicial</label>
              <input
                id="nueva-contrasena"
                type="password"
                autoComplete="new-password"
                required
                aria-describedby="ayuda-contrasena"
                value={formulario.contrasenaInicial}
                onChange={(e) =>
                  setFormulario({ ...formulario, contrasenaInicial: e.target.value })
                }
              />
              <p id="ayuda-contrasena" className="campo__ayuda">
                La valida el servidor (valor inicial: mínimo 12 caracteres y sin incluir el nombre
                de usuario). Comuníquela a la persona por un medio seguro.
              </p>
            </div>
            <button
              type="submit"
              className="boton boton--primario boton--bloque"
              disabled={ocupado}
            >
              {ocupado && <span className="indicador-carga" aria-hidden="true" />}
              Crear cuenta
            </button>
          </form>
        </div>
      </div>
    </section>
  );
}
