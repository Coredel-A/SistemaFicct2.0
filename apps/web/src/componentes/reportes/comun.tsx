import { Link } from 'react-router';
import type { Opciones, Reporte, Filtros, Area } from '../../api/reportes.ts';
import { fechaHora } from '../../formato.ts';
import { Campo } from '../comunes.tsx';

/** De dónde sale una cifra: periodo, fuente, último registro y momento del cálculo. */
export function Origen({ reporte: r }: Readonly<{ reporte: Reporte }>) {
  return (
    <dl className="origen">
      <div>
        <dt>Periodo</dt>
        <dd>{r.periodo}</dd>
      </div>
      <div>
        <dt>Fuente</dt>
        <dd>{r.fuente}</dd>
      </div>
      <div>
        <dt>{r.area === 'ALERTAS' ? 'Última atención' : 'Último registro'}</dt>
        <dd>
          {r.actualizadoEn
            ? fechaHora(r.actualizadoEn)
            : r.area === 'ALERTAS'
              ? 'Ninguna'
              : 'Ninguno'}
        </dd>
      </div>
      <div>
        <dt>Calculado</dt>
        <dd>{fechaHora(r.calculadoEn)}</dd>
      </div>
    </dl>
  );
}

export function ErrorConReintento({
  mensaje,
  onReintentar,
}: Readonly<{ mensaje: string; onReintentar: () => void }>) {
  return (
    <div role="alert" className="mensaje mensaje--error">
      <p>{mensaje}</p>
      <button
        type="button"
        className="boton boton--secundario boton--pequeno"
        onClick={onReintentar}
      >
        Reintentar
      </button>
    </div>
  );
}

/** Datos incompletos: cambian la lectura de las cifras, por eso van antes que ellas. */
export function Avisos({ avisos }: Readonly<{ avisos: string[] }>) {
  return avisos.map((a) => (
    <p key={a} className="mensaje mensaje--aviso">
      {a}
    </p>
  ));
}

/** Filtros de las áreas indicadas. Se aplican al cambiarlos y quedan en la dirección web. */
export function CamposFiltro({
  areas,
  opciones,
  filtros,
  onCambiar,
}: Readonly<{
  areas: Area[];
  opciones: Opciones;
  filtros: Filtros;
  onCambiar: (cambios: Partial<Filtros>) => void;
}>) {
  const usa = (...cuales: Area[]) => cuales.some((a) => areas.includes(a));
  const varias = areas.length > 1;
  return (
    <div className="barra-filtros" role="group" aria-label="Filtros">
      <div className="barra-filtros__fila">
        {usa('CORRESPONDENCIA', 'EVENTOS') && (
          <fieldset className="filtro-fechas">
            <legend>{varias ? 'Correspondencia y eventos' : 'Fechas'}</legend>
            <Campo id="filtro-desde" etiqueta="Desde">
              <input
                id="filtro-desde"
                type="date"
                value={filtros.desde || opciones.desde}
                max={filtros.hasta || opciones.hasta}
                onChange={(e) => onCambiar({ desde: e.target.value })}
              />
            </Campo>
            <Campo id="filtro-hasta" etiqueta="Hasta">
              <input
                id="filtro-hasta"
                type="date"
                value={filtros.hasta || opciones.hasta}
                min={filtros.desde || opciones.desde}
                onChange={(e) => onCambiar({ hasta: e.target.value })}
              />
            </Campo>
          </fieldset>
        )}
        {usa('TRAMITES') && (
          <Selector
            id="filtro-tramites"
            etiqueta={varias ? 'Trámites: periodo' : 'Periodo académico'}
            valor={filtros.tramites}
            porDefecto="Todos"
            valores={opciones.periodosTramites}
            onCambiar={(tramites) => onCambiar({ tramites })}
          />
        )}
        {usa('OFERTA') && (
          <Selector
            id="filtro-oferta"
            etiqueta={varias ? 'Oferta: periodo' : 'Periodo de la oferta'}
            valor={filtros.oferta}
            porDefecto="Último registrado"
            valores={opciones.periodosOferta}
            onCambiar={(oferta) => onCambiar({ oferta })}
          />
        )}
        {usa('POA') && (
          <Selector
            id="filtro-gestion"
            etiqueta={varias ? 'POA: gestión' : 'Gestión'}
            valor={filtros.gestion}
            porDefecto="La más reciente"
            valores={opciones.gestionesPoa.map(String)}
            onCambiar={(gestion) => onCambiar({ gestion })}
          />
        )}
      </div>
    </div>
  );
}

function Selector({
  id,
  etiqueta,
  valor,
  porDefecto,
  valores,
  onCambiar,
}: Readonly<{
  id: string;
  etiqueta: string;
  valor: string;
  porDefecto: string;
  valores: string[];
  onCambiar: (valor: string) => void;
}>) {
  return (
    <Campo id={id} etiqueta={etiqueta}>
      <select id={id} value={valor} onChange={(e) => onCambiar(e.target.value)}>
        <option value="">{porDefecto}</option>
        {valores.map((v) => (
          <option key={v} value={v}>
            {v}
          </option>
        ))}
      </select>
    </Campo>
  );
}

/** Enlace al reporte de un área, con los mismos filtros. */
export function EnlaceReporte({ area, titulo }: Readonly<{ area: Area; titulo: string }>) {
  return (
    <Link
      to={{ pathname: `/reportes/${area.toLowerCase()}`, search: location.search }}
      className="enlace"
      aria-label={`Ver reporte de ${titulo}`}
    >
      Ver reporte
    </Link>
  );
}
