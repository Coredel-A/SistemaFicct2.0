import { useState } from 'react';
import type {
  ClaseFechas,
  DatosFechas,
  DatosTemporada,
  Temporada,
  TipoTramite,
} from '../../api/solicitudes.ts';
import { fecha } from '../../formato.ts';
import CajonFormulario from '../CajonFormulario.tsx';
import { Campo } from '../comunes.tsx';
import type { Comun } from './AccionesSolicitud.tsx';
import CampoPeriodo from './CampoPeriodo.tsx';
import { CLASE_FECHAS } from './textos.ts';
import { useCampos } from './useCampos.ts';

/** Documento que autoriza las fechas (DEC-F-020): se adjunta si se tiene. */
function CampoAutorizacion({ onElegir }: Readonly<{ onElegir: (archivo?: File) => void }>) {
  return (
    <Campo
      id="temp-documento"
      etiqueta="Documento que lo autoriza"
      opcional
      completo
      ayuda="Resolución, comunicado u oficio, en PDF."
    >
      <input
        id="temp-documento"
        type="file"
        accept=".pdf"
        aria-describedby="temp-documento-ayuda"
        onChange={(e) => onElegir(e.target.files?.[0])}
      />
    </Campo>
  );
}

/** Alta de una temporada: un trámite, un periodo y sus fechas de recepción. */
export function FormularioTemporada({
  tipos,
  onEnviar,
  ...comun
}: Readonly<
  Comun & {
    tipos: TipoTramite[];
    onEnviar: (d: DatosTemporada, documento?: File) => void;
  }
>) {
  const { datos, cambiar, campo, sucio } = useCampos('temp', {
    tipoTramite: '',
    periodo: '',
    desde: '',
    hasta: '',
  });
  const [documento, setDocumento] = useState<File>();
  return (
    <CajonFormulario
      {...comun}
      titulo="Nueva temporada"
      subtitulo="Solo se reciben documentos entre estas fechas. Después se pueden ampliar."
      sucio={sucio || documento !== undefined}
      textoEnviar="Crear temporada"
      onEnviar={() => onEnviar(datos, documento)}
    >
      <Campo id="temp-tipoTramite" etiqueta="Trámite">
        <select required {...campo('tipoTramite')}>
          <option value="">Seleccione…</option>
          {tipos.map((t) => (
            <option key={t.codigo} value={t.codigo} disabled={!t.habilitado}>
              {t.nombre}
              {t.habilitado ? '' : ' (no habilitado)'}
            </option>
          ))}
        </select>
      </Campo>
      <CampoPeriodo
        id="temp-periodo"
        requerido
        valor={datos.periodo}
        onCambiar={(periodo) => cambiar({ periodo })}
      />
      <Campo id="temp-desde" etiqueta="Se recibe desde">
        <input type="date" required {...campo('desde')} />
      </Campo>
      <Campo id="temp-hasta" etiqueta="Hasta">
        <input type="date" required min={datos.desde || undefined} {...campo('hasta')} />
      </Campo>
      <CampoAutorizacion onElegir={setDocumento} />
    </CajonFormulario>
  );
}

/** Ampliación del plazo o corrección de las fechas; las anteriores se conservan. */
export function FormularioFechas({
  temporada,
  onEnviar,
  ...comun
}: Readonly<
  Comun & {
    temporada: Temporada;
    onEnviar: (d: DatosFechas, documento?: File) => void;
  }
>) {
  const [clase, setClase] = useState<ClaseFechas>('AMPLIACION');
  const { datos, campo, sucio } = useCampos('temp', { desde: '', hasta: '' });
  const [documento, setDocumento] = useState<File>();
  const amplia = clase === 'AMPLIACION';
  return (
    <CajonFormulario
      {...comun}
      titulo="Cambiar fechas"
      subtitulo={`Ahora se recibe del ${fecha(temporada.desde)} al ${fecha(temporada.hasta)}. Estas fechas quedan en el historial.`}
      sucio={sucio || documento !== undefined}
      textoEnviar="Guardar fechas"
      // Una ampliación conserva la fecha de inicio.
      onEnviar={() => onEnviar({ ...datos, clase, desde: amplia ? '' : datos.desde }, documento)}
    >
      <fieldset className="campo campo--grupo">
        <legend>Motivo</legend>
        {(['AMPLIACION', 'CORRECCION'] as const).map((c) => (
          <label key={c} className="casilla">
            <input
              type="radio"
              name="temp-clase"
              checked={clase === c}
              onChange={() => setClase(c)}
            />
            {CLASE_FECHAS[c]}
          </label>
        ))}
      </fieldset>
      {!amplia && (
        <Campo id="temp-desde" etiqueta="Se recibe desde">
          <input type="date" required {...campo('desde')} />
        </Campo>
      )}
      <Campo id="temp-hasta" etiqueta={amplia ? 'Nuevo cierre' : 'Hasta'}>
        <input
          type="date"
          required
          min={(amplia ? temporada.hasta : datos.desde) || undefined}
          {...campo('hasta')}
        />
      </Campo>
      <CampoAutorizacion onElegir={setDocumento} />
    </CajonFormulario>
  );
}
