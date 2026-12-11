import { useState } from 'react';
import Icono, { type NombreIcono } from '../Icono.tsx';
import { Paginacion } from '../Paginacion.tsx';
import { ETIQUETA_ADVERTENCIA, type AvisoHorario } from './horario.ts';
import { esCruce, type GrupoVista } from './modelo.ts';
import { usePaginaLocal } from './usePaginaLocal.ts';

interface Props {
  avisos: AvisoHorario[];
  grupos: GrupoVista[];
  editable: boolean;
  onAbrirGrupo: (clave: string) => void;
}

const POR_PAGINA = 10;

const TIPOS: { tipo: AvisoHorario['tipo']; icono: NombreIcono }[] = [
  { tipo: 'DOCENTE_SOLAPADO', icono: 'docente' },
  { tipo: 'SESIONES_SOLAPADAS', icono: 'horario' },
  { tipo: 'GRUPO_SIN_DOCENTE', icono: 'docente' },
  { tipo: 'GRUPO_SIN_HORARIO', icono: 'horario' },
  // Solo la calcula la API (el freno es configurable); se muestra cuando la hay.
  { tipo: 'CAPACIDAD_SOBRE_FRENO', icono: 'alerta' },
];

/** Advertencias por tipo, con acceso al grupo. Son consultivas: se muestran, no se resuelven. */
export default function PanelAdvertencias({
  avisos,
  grupos,
  editable,
  onAbrirGrupo,
}: Readonly<Props>) {
  const [tipo, setTipo] = useState<AvisoHorario['tipo']>();
  // Los cruces van primero.
  const visibles = avisos
    .filter((a) => !tipo || a.tipo === tipo)
    .sort((a, b) => Number(esCruce(b)) - Number(esCruce(a)));
  const { resultado, irA } = usePaginaLocal(visibles, POR_PAGINA, tipo ?? '');
  const porClave = new Map(grupos.map((g) => [g.clave, g]));

  return (
    <div className="tarjeta avisos">
      <p className="nota">
        Son informativas: el sistema no cambia horarios, docentes ni grupos.
        {editable && ' Puede registrar la oferta con advertencias.'}
      </p>
      <div className="avisos__tipos" role="group" aria-label="Tipo de advertencia">
        {TIPOS.map(({ tipo: t, icono }) => {
          const cantidad = avisos.filter((a) => a.tipo === t).length;
          if (t === 'CAPACIDAD_SOBRE_FRENO' && cantidad === 0) return null;
          const tono =
            cantidad === 0
              ? ''
              : esCruce({ tipo: t })
                ? ' avisos__tipo--critico'
                : ' avisos__tipo--aviso';
          return (
            <button
              key={t}
              type="button"
              className={`avisos__tipo${tono}`}
              aria-pressed={tipo === t}
              onClick={() => setTipo(tipo === t ? undefined : t)}
            >
              <Icono nombre={cantidad === 0 ? 'correcto' : icono} />
              <strong>{cantidad}</strong> <span>{ETIQUETA_ADVERTENCIA[t]}</span>
            </button>
          );
        })}
      </div>
      {visibles.length === 0 ? (
        <p className="mensaje mensaje--exito">
          {tipo
            ? 'No hay advertencias de este tipo.'
            : 'Sin advertencias de horario ni datos faltantes.'}
        </p>
      ) : (
        <ul className="avisos__lista" aria-label="Advertencias">
          {resultado.elementos.map((a) => (
            <li
              key={`${a.tipo}-${a.grupos.join('-')}-${a.mensaje}`}
              className={`avisos__item${esCruce(a) ? ' avisos__item--critico' : ''}`}
            >
              <Icono nombre="alerta" />
              <div>
                <strong>{ETIQUETA_ADVERTENCIA[a.tipo]}</strong>
                <p>{a.mensaje}</p>
              </div>
              <div className="avisos__acciones">
                {a.grupos.map((clave) => {
                  const g = porClave.get(clave);
                  if (!g) return null;
                  return (
                    <button
                      key={clave}
                      type="button"
                      className="boton boton--secundario boton--pequeno"
                      onClick={() => onAbrirGrupo(clave)}
                    >
                      {editable ? 'Editar' : 'Ver'} {g.materiaSigla} · {g.codigo}
                    </button>
                  );
                })}
              </div>
            </li>
          ))}
        </ul>
      )}
      {visibles.length > POR_PAGINA && <Paginacion resultado={resultado} onCambiar={irA} />}
    </div>
  );
}
