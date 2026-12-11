import { useState } from 'react';
import Icono from '../Icono.tsx';
import { Paginacion } from '../Paginacion.tsx';
import type { AvisoHorario } from './horario.ts';
import {
  CLASE_ESTADO_MATERIA,
  claveSemestre,
  enSemestre,
  estadoDeMateria,
  ETIQUETA_ESTADO_MATERIA,
  mismaSigla,
  type EstadoMateria,
  type GrupoVista,
  type MateriaVista,
} from './modelo.ts';
import { usePaginaLocal } from './usePaginaLocal.ts';

interface Props {
  materias: MateriaVista[];
  grupos: GrupoVista[];
  avisos: AvisoHorario[];
  semestre: string;
  editable: boolean;
  /** Con oferta de referencia se puede filtrar por lo que cambió. */
  conReferencia: boolean;
  onAbrir: (sigla: string) => void;
}

const POR_PAGINA = 12;

const sinTildes = (t: string) => t.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase();

/** Explorador compacto: una fila por materia; sus grupos se abren en el panel lateral. */
export default function ExploradorMaterias({
  materias,
  grupos,
  avisos,
  semestre,
  editable,
  conReferencia,
  onAbrir,
}: Readonly<Props>) {
  const [texto, setTexto] = useState('');
  const [estado, setEstado] = useState('');
  const [tipo, setTipo] = useState('');
  const [soloCambios, setSoloCambios] = useState(false);

  const buscado = sinTildes(texto.trim());
  const filas = materias
    .map((m) => {
      const suyos = grupos.filter((g) => mismaSigla(g.materiaSigla, m.sigla));
      return { m, suyos, estado: estadoDeMateria(m, suyos, avisos) };
    })
    .filter(
      ({ m, suyos, estado: e }) =>
        // Al buscar por nombre se recorre toda la oferta, sin importar el semestre.
        (buscado
          ? sinTildes(`${m.sigla} ${m.nombre}`).includes(buscado)
          : enSemestre(m, semestre)) &&
        (estado === '' || e === estado) &&
        (tipo === '' || (tipo === 'ELECTIVA') === m.electiva) &&
        (!soloCambios || suyos.some((g) => g.cambio)),
    );
  const { resultado, irA } = usePaginaLocal(
    filas,
    POR_PAGINA,
    [buscado, estado, tipo, soloCambios, semestre].join('|'),
  );
  const estados = (Object.keys(ETIQUETA_ESTADO_MATERIA) as EstadoMateria[]).filter(
    (e) => editable || (e !== 'SIN_GRUPOS' && e !== 'FUERA_DE_MALLA'),
  );

  return (
    <div className="tarjeta tarjeta--tabla">
      <div className="explorador__filtros" role="search" aria-label="Filtrar materias">
        <div className="campo explorador__buscar">
          <label htmlFor="oferta-buscar">Buscar materia</label>
          <input
            id="oferta-buscar"
            type="search"
            placeholder="Sigla o nombre"
            value={texto}
            onChange={(e) => setTexto(e.target.value)}
          />
        </div>
        <div className="campo">
          <label htmlFor="oferta-estado">Estado</label>
          <select id="oferta-estado" value={estado} onChange={(e) => setEstado(e.target.value)}>
            <option value="">Todos</option>
            {estados.map((e) => (
              <option key={e} value={e}>
                {ETIQUETA_ESTADO_MATERIA[e]}
              </option>
            ))}
          </select>
        </div>
        <div className="campo">
          <label htmlFor="oferta-tipo">Tipo</label>
          <select id="oferta-tipo" value={tipo} onChange={(e) => setTipo(e.target.value)}>
            <option value="">Todas</option>
            <option value="OBLIGATORIA">Obligatorias</option>
            <option value="ELECTIVA">Electivas</option>
          </select>
        </div>
        {conReferencia && (
          <label className="casilla">
            <input
              type="checkbox"
              checked={soloCambios}
              onChange={(e) => setSoloCambios(e.target.checked)}
            />
            Solo con cambios
          </label>
        )}
      </div>
      <section className="tabla-desplazable" aria-label="Materias" tabIndex={0}>
        <table className="tabla-compacta">
          <thead>
            <tr>
              <th scope="col">Materia</th>
              <th scope="col">Semestre</th>
              <th scope="col">Grupos</th>
              <th scope="col">Docentes</th>
              <th scope="col">Estado</th>
              <th scope="col">
                <span className="solo-lector">Acción</span>
              </th>
            </tr>
          </thead>
          <tbody>
            {filas.length === 0 && (
              <tr>
                <td colSpan={6} className="tabla__vacia">
                  {materias.length === 0 && editable
                    ? 'Elija una versión de malla para ver sus materias.'
                    : 'Ninguna materia coincide con los filtros.'}
                </td>
              </tr>
            )}
            {resultado.elementos.map(({ m, suyos, estado: e }) => {
              const docentes = new Set(suyos.flatMap((g) => (g.docente ? [g.docente.id] : [])));
              const cambiados = suyos.filter((g) => g.cambio).length;
              return (
                <tr key={m.sigla}>
                  <td>
                    <span className="celda-principal">
                      <strong>{m.sigla}</strong> · {m.nombre}
                    </span>
                    {m.electiva && <span className="celda-secundaria">Electiva</span>}
                  </td>
                  <td>{claveSemestre(m.semestre) === 'E' ? '—' : m.semestre}</td>
                  <td>{suyos.length}</td>
                  <td>{docentes.size}</td>
                  <td>
                    <span className={`etiqueta ${CLASE_ESTADO_MATERIA[e]}`}>
                      {ETIQUETA_ESTADO_MATERIA[e]}
                    </span>{' '}
                    {cambiados > 0 && (
                      <span className="etiqueta etiqueta--recibida">
                        {cambiados} {cambiados === 1 ? 'cambio' : 'cambios'}
                      </span>
                    )}
                  </td>
                  <td className="tabla__acciones">
                    <button
                      type="button"
                      className="boton boton--secundario boton--pequeno"
                      onClick={() => onAbrir(m.sigla)}
                    >
                      {editable && <Icono nombre={suyos.length === 0 ? 'mas' : 'editar'} />}
                      {!editable
                        ? 'Ver grupos'
                        : suyos.length === 0
                          ? 'Agregar grupo'
                          : 'Gestionar'}{' '}
                      <span className="solo-lector">de {m.sigla}</span>
                    </button>
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </section>
      {filas.length > POR_PAGINA && (
        <div className="explorador__pie">
          <Paginacion resultado={resultado} onCambiar={irA} />
        </div>
      )}
    </div>
  );
}
