import { useEffect, useId, useState, type KeyboardEvent } from 'react';
import { buscarDocentesActivos } from '../api/docentes.ts';

export interface OpcionDocente {
  id: number;
  nombreCompleto: string;
}

/** Espera tras la última tecla antes de consultar al servidor. */
const ESPERA_MS = 200;

interface Props {
  elegidos: OpcionDocente[];
  onCambiar: (elegidos: OpcionDocente[]) => void;
  /** Texto accesible, p. ej. "Docentes de la sesión 1". */
  etiqueta: string;
  maximo?: number;
}

/**
 * Elección de docentes activos escribiendo parte del nombre: el servidor devuelve solo las
 * primeras coincidencias (sin distinguir tildes ni mayúsculas), sin cargar el directorio completo.
 * Los elegidos aparecen como etiquetas que se pueden quitar.
 */
export default function BuscadorDocentes({
  elegidos,
  onCambiar,
  etiqueta,
  maximo = 5,
}: Readonly<Props>) {
  const id = useId();
  const [texto, setTexto] = useState('');
  const [abierto, setAbierto] = useState(false);
  const [activo, setActivo] = useState(0);
  const [respuesta, setRespuesta] = useState<{
    consulta: string;
    lista: OpcionDocente[];
    fallo: boolean;
  }>();
  const consulta = texto.trim();
  const lleno = elegidos.length >= maximo;

  useEffect(() => {
    if (!consulta) return;
    let vigente = true;
    const temporizador = window.setTimeout(() => {
      buscarDocentesActivos(consulta)
        .then((lista) => {
          if (vigente) setRespuesta({ consulta, lista, fallo: false });
        })
        .catch(() => {
          if (vigente) setRespuesta({ consulta, lista: [], fallo: true });
        });
    }, ESPERA_MS);
    return () => {
      vigente = false;
      window.clearTimeout(temporizador);
    };
  }, [consulta]);

  const vigente = consulta && respuesta?.consulta === consulta ? respuesta : undefined;
  const resultados = (vigente?.lista ?? []).filter((d) => !elegidos.some((e) => e.id === d.id));
  const mostrar = abierto && resultados.length > 0;
  const indice = Math.min(activo, Math.max(resultados.length - 1, 0));

  function elegir(docente: OpcionDocente) {
    onCambiar([...elegidos, { id: docente.id, nombreCompleto: docente.nombreCompleto }]);
    setTexto('');
    setActivo(0);
  }

  function teclas(e: KeyboardEvent<HTMLInputElement>) {
    if (e.key === 'ArrowDown') {
      e.preventDefault();
      setAbierto(true);
      setActivo((i) => Math.min(i + 1, resultados.length - 1));
    } else if (e.key === 'ArrowUp') {
      e.preventDefault();
      setActivo((i) => Math.max(i - 1, 0));
    } else if (e.key === 'Enter') {
      // Enter elige la opción resaltada y nunca envía el formulario desde el buscador.
      e.preventDefault();
      const opcion = resultados[indice];
      if (mostrar && opcion) elegir(opcion);
    } else if (e.key === 'Escape' && abierto && consulta) {
      e.preventDefault();
      setAbierto(false);
    }
  }

  let estado: string | undefined;
  if (abierto && consulta) {
    if (!vigente) estado = 'Buscando…';
    else if (vigente.fallo) estado = 'No se pudo buscar. Intente de nuevo.';
    else if (resultados.length === 0) estado = `Ningún docente activo coincide con «${consulta}».`;
  }

  return (
    <div className="buscador-docentes">
      {elegidos.length > 0 && (
        <ul className="buscador-docentes__elegidos" aria-label={etiqueta}>
          {elegidos.map((d) => (
            <li key={d.id} className="etiqueta-docente">
              <span>{d.nombreCompleto}</span>
              <button
                type="button"
                className="etiqueta-docente__quitar"
                onClick={() => onCambiar(elegidos.filter((x) => x.id !== d.id))}
              >
                <span aria-hidden="true">×</span>
                <span className="solo-lector">Quitar a {d.nombreCompleto}</span>
              </button>
            </li>
          ))}
        </ul>
      )}
      {!lleno && (
        <div className="buscador-docentes__campo">
          <input
            type="search"
            role="combobox"
            aria-label={`Buscar docente para ${etiqueta.toLowerCase()}`}
            aria-autocomplete="list"
            aria-expanded={mostrar}
            aria-controls={`${id}-opciones`}
            aria-activedescendant={mostrar ? `${id}-opcion-${indice}` : undefined}
            placeholder="Escriba el nombre del docente"
            autoComplete="off"
            value={texto}
            onChange={(e) => {
              setTexto(e.target.value);
              setAbierto(true);
              setActivo(0);
            }}
            onFocus={() => setAbierto(true)}
            onBlur={() => setAbierto(false)}
            onKeyDown={teclas}
          />
          <ul
            id={`${id}-opciones`}
            role="listbox"
            aria-label={`Docentes que coinciden para ${etiqueta.toLowerCase()}`}
            className="buscador-docentes__opciones"
            hidden={!mostrar}
          >
            {mostrar &&
              resultados.map((d, i) => (
                <li
                  key={d.id}
                  id={`${id}-opcion-${i}`}
                  role="option"
                  aria-selected={i === indice}
                  className="buscador-docentes__opcion"
                  // mousedown evita que el blur del campo cierre la lista antes del clic.
                  onMouseDown={(e) => {
                    e.preventDefault();
                    elegir(d);
                  }}
                >
                  {d.nombreCompleto}
                </li>
              ))}
          </ul>
          {estado && (
            <p className="campo__ayuda" role="status">
              {estado}
            </p>
          )}
        </div>
      )}
    </div>
  );
}
