import { useState } from 'react';
import type { ConfiguracionAdjuntos } from '../../api/correspondencia.ts';
import type {
  Autoridad,
  DetalleSolicitud,
  registrarDerivacion,
  registrarDeterminacion,
  registrarRespuestaExterna,
  Requisito,
  ResultadoDeterminacion,
  SituacionRequisito,
  VerificacionRequisito,
} from '../../api/solicitudes.ts';
import { fecha } from '../../formato.ts';
import CajonFormulario from '../CajonFormulario.tsx';
import { Campo } from '../comunes.tsx';
import type { ErrorMostrado } from '../useManejoErrores.ts';
import CampoDocumentos from './CampoDocumentos.tsx';
import { documentosValidos } from './documentos.ts';
import { AUTORIDAD, hoy, listaMaterias, REQUISITO, SITUACION, textoFaltantes } from './textos.ts';
import { useCampos } from './useCampos.ts';

export interface Comun {
  ocupado: boolean;
  error?: ErrorMostrado;
  onCerrar: () => void;
}

export type DatosDeterminacion = Parameters<typeof registrarDeterminacion>[1];

const RESULTADOS: ResultadoDeterminacion[] = ['APROBADA', 'RECHAZADA', 'OBSERVADA'];
/** Motivo habitual en casos especiales: los cupos se miran fuera del sistema. */
const SIN_CUPO = 'No hay cupo en el grupo solicitado.';

/** Documento ya adjunto que respalda un hecho. */
function Respaldo({
  detalle,
  ...control
}: Readonly<{ detalle: DetalleSolicitud } & ReturnType<ReturnType<typeof useCampos>['campo']>>) {
  if (detalle.adjuntos.length === 0) {
    return (
      <p className="nota nota--pequena">
        Para indicar un documento de respaldo, adjúntelo antes a la solicitud.
      </p>
    );
  }
  return (
    <Campo id={control.id} etiqueta="Documento de respaldo" opcional>
      <select {...control}>
        <option value="">Ninguno</option>
        {detalle.adjuntos.map((a) => (
          <option key={a.id} value={a.id}>
            {a.nombreOriginal}
          </option>
        ))}
      </select>
    </Campo>
  );
}

const evidencia = (valor: string) => (valor ? { adjuntoEvidenciaId: Number(valor) } : {});

export function FormularioActuacion({
  onEnviar,
  ...comun
}: Readonly<
  Comun & {
    onEnviar: (d: {
      tipo: 'ACTUACION' | 'OBSERVACION';
      descripcion: string;
      fechaEvento: string;
    }) => void;
  }
>) {
  const { datos, campo, sucio } = useCampos('act', {
    tipo: 'ACTUACION',
    descripcion: '',
    fechaEvento: '',
  });
  return (
    <CajonFormulario
      {...comun}
      titulo="Registrar actuación"
      sucio={sucio}
      textoEnviar="Guardar actuación"
      onEnviar={() =>
        onEnviar({ ...datos, tipo: datos.tipo === 'OBSERVACION' ? 'OBSERVACION' : 'ACTUACION' })
      }
    >
      <Campo id="act-tipo" etiqueta="Tipo">
        <select {...campo('tipo')}>
          <option value="ACTUACION">Actuación</option>
          <option value="OBSERVACION">Observación</option>
        </select>
      </Campo>
      <Campo id="act-descripcion" etiqueta="Descripción">
        <textarea required rows={4} maxLength={4000} {...campo('descripcion')} />
      </Campo>
      <Campo id="act-fechaEvento" etiqueta="Fecha" opcional>
        <input type="date" max={hoy()} {...campo('fechaEvento')} />
      </Campo>
    </CajonFormulario>
  );
}

export function FormularioDerivacion({
  detalle,
  onEnviar,
  ...comun
}: Readonly<
  Comun & {
    detalle: DetalleSolicitud;
    onEnviar: (d: Parameters<typeof registrarDerivacion>[1]) => void;
  }
>) {
  const { datos, campo, sucio } = useCampos('der', {
    unidadDestino: detalle.tipoTramite.unidadSugerida ?? '',
    fechaDerivacion: '',
    descripcion: '',
    respaldo: '',
  });
  return (
    <CajonFormulario
      {...comun}
      titulo="Registrar derivación"
      subtitulo="Deja constancia de que la solicitud se envió a otra unidad. El sistema no la envía."
      sucio={sucio}
      textoEnviar="Guardar derivación"
      onEnviar={() => {
        const { respaldo, ...resto } = datos;
        onEnviar({ ...resto, ...evidencia(respaldo) });
      }}
    >
      <Campo id="der-unidadDestino" etiqueta="Unidad de destino">
        <input required maxLength={300} {...campo('unidadDestino')} />
      </Campo>
      <Campo id="der-fechaDerivacion" etiqueta="Fecha de envío">
        <input type="date" required max={hoy()} {...campo('fechaDerivacion')} />
      </Campo>
      <Campo id="der-descripcion" etiqueta="Detalle" opcional>
        <textarea rows={3} maxLength={4000} {...campo('descripcion')} />
      </Campo>
      <Respaldo detalle={detalle} {...campo('respaldo')} />
    </CajonFormulario>
  );
}

export function FormularioRespuesta({
  detalle,
  onEnviar,
  ...comun
}: Readonly<
  Comun & {
    detalle: DetalleSolicitud;
    onEnviar: (d: Parameters<typeof registrarRespuestaExterna>[1]) => void;
  }
>) {
  const derivaciones = detalle.historial.filter((h) => h.tipo === 'DERIVACION_EXTERNA');
  const ultima = derivaciones.at(-1);
  const { datos, campo, sucio } = useCampos('res', {
    derivacion: ultima ? String(ultima.id) : '',
    unidadOrigen: ultima?.unidadExterna ?? detalle.tipoTramite.unidadSugerida ?? '',
    fechaRespuesta: '',
    resultadoComunicado: '',
    descripcion: '',
    respaldo: '',
  });
  return (
    <CajonFormulario
      {...comun}
      titulo="Registrar respuesta externa"
      subtitulo="Lo que comunicó otra unidad. No reemplaza la determinación de las autoridades."
      sucio={sucio}
      textoEnviar="Guardar respuesta"
      onEnviar={() => {
        const { respaldo, derivacion, ...resto } = datos;
        onEnviar({
          ...resto,
          ...(derivacion ? { derivacionId: Number(derivacion) } : {}),
          ...evidencia(respaldo),
        });
      }}
    >
      {derivaciones.length > 0 && (
        <Campo id="res-derivacion" etiqueta="Responde a">
          <select {...campo('derivacion')}>
            <option value="">Ninguna derivación registrada</option>
            {derivaciones.map((d) => (
              <option key={d.id} value={d.id}>
                {d.unidadExterna} ({fecha(d.fechaEvento)})
              </option>
            ))}
          </select>
        </Campo>
      )}
      <Campo id="res-unidadOrigen" etiqueta="Unidad que respondió">
        <input required maxLength={300} {...campo('unidadOrigen')} />
      </Campo>
      <Campo id="res-fechaRespuesta" etiqueta="Fecha de la respuesta">
        <input type="date" required max={hoy()} {...campo('fechaRespuesta')} />
      </Campo>
      <Campo
        id="res-resultadoComunicado"
        etiqueta="Resultado comunicado"
        opcional
        ayuda="Con las palabras de esa unidad."
      >
        <input
          maxLength={1000}
          aria-describedby="res-resultadoComunicado-ayuda"
          {...campo('resultadoComunicado')}
        />
      </Campo>
      <Campo id="res-descripcion" etiqueta="Detalle" opcional>
        <textarea rows={3} maxLength={4000} {...campo('descripcion')} />
      </Campo>
      <Respaldo detalle={detalle} {...campo('respaldo')} />
    </CajonFormulario>
  );
}

export function FormularioRequisitos({
  detalle,
  requisitos,
  onEnviar,
  ...comun
}: Readonly<
  Comun & {
    detalle: DetalleSolicitud;
    requisitos: Requisito[];
    onEnviar: (requisitos: VerificacionRequisito[], observacion: string) => void;
  }
>) {
  const [original] = useState(
    () => new Map(detalle.verificaciones.map((v) => [v.requisitoId, v.situacion])),
  );
  const [valores, setValores] = useState(original);
  const { datos, campo, sucio } = useCampos('req', { observacion: '' });
  const cambios = [...valores]
    .filter(([id, situacion]) => original.get(id) !== situacion)
    .map(([requisitoId, situacion]) => ({ requisitoId, situacion }));
  return (
    <CajonFormulario
      {...comun}
      titulo="Verificar requisitos"
      subtitulo="Que falte un requisito queda anotado; no impide seguir con la solicitud."
      sucio={cambios.length > 0 || sucio}
      textoEnviar="Guardar requisitos"
      habilitado={cambios.length > 0}
      onEnviar={() => onEnviar(cambios, datos.observacion)}
    >
      {requisitos.map((r) => (
        <fieldset key={r.id} className="campo campo--grupo">
          <legend>{r.descripcion}</legend>
          <div className="opciones-en-linea">
            {(Object.keys(REQUISITO) as SituacionRequisito[]).map((s) => (
              <label key={s} className="casilla">
                <input
                  type="radio"
                  name={`requisito-${r.id}`}
                  checked={valores.get(r.id) === s}
                  onChange={() => setValores(new Map(valores).set(r.id, s))}
                />
                {REQUISITO[s].texto}
              </label>
            ))}
          </div>
        </fieldset>
      ))}
      <Campo id="req-observacion" etiqueta="Observación" opcional>
        <textarea rows={2} maxLength={4000} {...campo('observacion')} />
      </Campo>
    </CajonFormulario>
  );
}

export function FormularioDeterminacion({
  detalle,
  recordado,
  onEnviar,
  ...comun
}: Readonly<
  Comun & {
    detalle: DetalleSolicitud;
    /** Fecha y autoridades del resultado anterior, al registrar varios seguidos. */
    recordado?: Pick<DatosDeterminacion, 'fecha' | 'autoridades'>;
    onEnviar: (d: DatosDeterminacion) => void;
  }
>) {
  const { datos, cambiar, campo, sucio } = useCampos('det', {
    fecha: recordado?.fecha ?? '',
    motivo: '',
    respaldo: '',
  });
  const [resultado, setResultado] = useState<ResultadoDeterminacion>();
  const [autoridades, setAutoridades] = useState<Autoridad[]>(recordado?.autoridades ?? []);
  const exigeMotivo = resultado === 'RECHAZADA' || resultado === 'OBSERVADA';
  const { tipoTramite, ppa } = detalle;
  const faltantes = detalle.verificaciones.filter((v) => v.situacion === 'FALTA').length;
  return (
    <CajonFormulario
      {...comun}
      titulo="Registrar resultado"
      subtitulo={
        <>
          <strong>{detalle.estudianteNombre}</strong> · {ppa === null ? 'Sin PPA' : `PPA ${ppa}`}
          {tipoTramite.casoEspecial && ` · ${listaMaterias(detalle.materias)}`}
        </>
      }
      sucio={sucio || resultado !== undefined}
      textoEnviar="Guardar resultado"
      habilitado={resultado !== undefined && autoridades.length > 0}
      onEnviar={() =>
        resultado &&
        onEnviar({
          resultado,
          fecha: datos.fecha,
          autoridades,
          motivo: datos.motivo,
          ...evidencia(datos.respaldo),
        })
      }
    >
      {faltantes > 0 && (
        <p className="mensaje mensaje--aviso">{textoFaltantes(faltantes)} en esta solicitud.</p>
      )}
      <fieldset className="campo campo--grupo">
        <legend>Resultado</legend>
        <div className="opciones-en-linea">
          {RESULTADOS.map((r) => (
            <label key={r} className="casilla">
              <input
                type="radio"
                name="det-resultado"
                checked={resultado === r}
                onChange={() => setResultado(r)}
              />
              {SITUACION[r].texto}
            </label>
          ))}
        </div>
      </fieldset>
      <fieldset className="campo campo--grupo">
        <legend>Quiénes resolvieron</legend>
        {(Object.keys(AUTORIDAD) as Autoridad[]).map((a) => (
          <label key={a} className="casilla">
            <input
              type="checkbox"
              checked={autoridades.includes(a)}
              onChange={(e) =>
                setAutoridades(
                  e.target.checked ? [...autoridades, a] : autoridades.filter((x) => x !== a),
                )
              }
            />
            {AUTORIDAD[a]}
          </label>
        ))}
      </fieldset>
      <Campo id="det-fecha" etiqueta="Fecha en que se resolvió">
        <input type="date" required min={detalle.fechaRecepcion} max={hoy()} {...campo('fecha')} />
      </Campo>
      <Campo id="det-motivo" etiqueta="Motivo" opcional={!exigeMotivo}>
        <textarea rows={3} maxLength={4000} required={exigeMotivo} {...campo('motivo')} />
      </Campo>
      {resultado === 'RECHAZADA' && tipoTramite.casoEspecial && datos.motivo === '' && (
        <button
          type="button"
          className="boton boton--secundario boton--pequeno fila-materia__agregar"
          onClick={() => cambiar({ motivo: SIN_CUPO })}
        >
          Usar «{SIN_CUPO}»
        </button>
      )}
      <Respaldo detalle={detalle} {...campo('respaldo')} />
    </CajonFormulario>
  );
}

export function FormularioAnulacion({
  onEnviar,
  ...comun
}: Readonly<Comun & { onEnviar: (motivo: string) => void }>) {
  const { datos, campo, sucio } = useCampos('anu', { motivo: '' });
  return (
    <CajonFormulario
      {...comun}
      titulo="Anular solicitud"
      subtitulo="Se conserva con su historial y sus documentos, y deja de admitir cambios. No se puede revertir."
      sucio={sucio}
      peligro
      textoEnviar="Anular solicitud"
      habilitado={datos.motivo.trim() !== ''}
      onEnviar={() => onEnviar(datos.motivo)}
    >
      <Campo id="anu-motivo" etiqueta="Motivo de la anulación">
        <textarea required rows={3} maxLength={1000} {...campo('motivo')} />
      </Campo>
    </CajonFormulario>
  );
}

export function FormularioDocumentos({
  configuracion,
  onEnviar,
  ...comun
}: Readonly<
  Comun & { configuracion: ConfiguracionAdjuntos; onEnviar: (archivos: File[]) => void }
>) {
  const [archivos, setArchivos] = useState<File[]>([]);
  return (
    <CajonFormulario
      {...comun}
      titulo="Adjuntar documentos"
      sucio={archivos.length > 0}
      textoEnviar={archivos.length > 1 ? `Subir ${archivos.length} documentos` : 'Subir documento'}
      habilitado={archivos.length > 0 && documentosValidos(archivos, configuracion)}
      onEnviar={() => onEnviar(archivos)}
    >
      <CampoDocumentos
        id="sol-documentos"
        configuracion={configuracion}
        archivos={archivos}
        onCambiar={setArchivos}
        deshabilitado={comun.ocupado}
      />
    </CajonFormulario>
  );
}

export function FormularioCierre({
  onEnviar,
  ...comun
}: Readonly<Comun & { onEnviar: (descripcion: string) => void }>) {
  const { datos, campo, sucio } = useCampos('fin', { descripcion: '' });
  return (
    <CajonFormulario
      {...comun}
      titulo="Finalizar trámite"
      subtitulo="Para cuando ya no queda nada por hacer: el resultado se comunicó o la inscripción se completó."
      sucio={sucio}
      textoEnviar="Finalizar trámite"
      onEnviar={() => onEnviar(datos.descripcion)}
    >
      <Campo id="fin-descripcion" etiqueta="Cómo se cerró" opcional>
        <textarea rows={3} maxLength={4000} {...campo('descripcion')} />
      </Campo>
    </CajonFormulario>
  );
}
