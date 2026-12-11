import { useState, type FormEvent } from 'react';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  agregarDocumentoOferta,
  ETIQUETA_DOCUMENTO_OFERTA,
  rutaDocumentoOferta,
  type DetalleOferta,
  type TipoDocumentoOferta,
} from '../../api/oferta.ts';
import { fechaHora } from '../../formato.ts';
import MensajeError from '../MensajeError.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';

interface Props {
  detalle: DetalleOferta;
  puedeAgregar: boolean;
  onAgregado: (d: DetalleOferta) => void;
  onSesionTerminada: (error: ErrorApi) => void;
}

/** Cronograma y autorización de una oferta (MOD-06). Los documentos anteriores se conservan. */
export default function DocumentosOferta({
  detalle,
  puedeAgregar,
  onAgregado,
  onSesionTerminada,
}: Readonly<Props>) {
  const id = detalle.oferta.id;
  const [tipo, setTipo] = useState<TipoDocumentoOferta>('CRONOGRAMA');
  const [documento, setDocumento] = useState<File>();
  const [enviando, setEnviando] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);

  async function enviar(e: FormEvent) {
    e.preventDefault();
    if (!documento) {
      setError({ mensaje: 'Elija el documento en PDF.', detalles: [] });
      return;
    }
    setEnviando(true);
    setError(undefined);
    try {
      onAgregado(await agregarDocumentoOferta(id, tipo, documento));
      setDocumento(undefined);
    } catch (err) {
      manejar(err);
    } finally {
      setEnviando(false);
    }
  }

  return (
    <section className="tarjeta plan-estado" aria-labelledby="titulo-documentos-oferta">
      <h2 id="titulo-documentos-oferta">Cronograma y autorización</h2>
      {detalle.documentos.length === 0 ? (
        <p className="nota">Aún no hay documentos.</p>
      ) : (
        <ul className="plan-estado__historial">
          {detalle.documentos.map((d) => (
            <li key={d.documento.id}>
              {ETIQUETA_DOCUMENTO_OFERTA[d.tipo]}:{' '}
              <a className="enlace" href={rutaDocumentoOferta(id, d.documento.id)} download>
                {d.documento.nombre}
              </a>{' '}
              <span className="nota nota--pequena">
                {fechaHora(d.registradoEn)} · {d.registradoPor.nombreCompleto}
              </span>
            </li>
          ))}
        </ul>
      )}
      {puedeAgregar && (
        // La clave vacía el selector de archivo después de adjuntar.
        <form
          key={detalle.documentos.length}
          className="filtros"
          onSubmit={enviar}
          aria-label="Adjuntar documento de la oferta"
        >
          <div className="campo">
            <label htmlFor="oferta-documento-tipo">Documento</label>
            <select
              id="oferta-documento-tipo"
              value={tipo}
              onChange={(e) => setTipo(e.target.value as TipoDocumentoOferta)}
            >
              <option value="CRONOGRAMA">Cronograma</option>
              <option value="AUTORIZACION">Autorización</option>
              <option value="APROBACION_VICEDECANO">Aprobación del Vicedecano</option>
            </select>
          </div>
          <div className="campo">
            <label htmlFor="oferta-documento-archivo">Archivo PDF</label>
            <input
              id="oferta-documento-archivo"
              type="file"
              accept=".pdf"
              onChange={(e) => setDocumento(e.target.files?.[0])}
            />
          </div>
          <div className="filtros__acciones">
            <button type="submit" className="boton boton--secundario" disabled={enviando}>
              {enviando ? 'Adjuntando…' : 'Adjuntar'}
            </button>
          </div>
        </form>
      )}
      <MensajeError error={error} />
    </section>
  );
}
