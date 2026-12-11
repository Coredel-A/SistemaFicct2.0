import { useState } from 'react';
import type { ErrorApi } from '../../api/cliente.ts';
import { registrarOficioMesa, type DetalleMesaCurso, type OficioCpd } from '../../api/mesas.ts';
import { fecha, fechaHora } from '../../formato.ts';
import CajonFormulario from '../CajonFormulario.tsx';
import { Campo } from '../comunes.tsx';
import TablaDatos from '../TablaDatos.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';
import { useNotificar } from '../useNotificar.ts';

interface Props {
  detalle: DetalleMesaCurso;
  puedeRegistrar: boolean;
  onRegistrado: (d: DetalleMesaCurso) => void;
  onSesionTerminada: (error: ErrorApi) => void;
}

/**
 * Oficios con que se remitió al CPD una versión aceptada (DEC-F-017, validado el 2026-12-11). El
 * código es el de la comunicación emitida: el sistema no genera correlativos ni envía nada.
 */
export default function OficiosCpd({
  detalle,
  puedeRegistrar,
  onRegistrado,
  onSesionTerminada,
}: Readonly<Props>) {
  const notificar = useNotificar();
  const [abierto, setAbierto] = useState(false);
  const v = detalle.seleccionada.version;

  return (
    <section className="detalle__bloque" aria-labelledby="titulo-oficios-cpd">
      <div className="tarjeta__cabecera">
        <h2 id="titulo-oficios-cpd" className="subtitulo">
          Remisión al CPD
        </h2>
        {puedeRegistrar && (
          <button type="button" className="boton boton--primario" onClick={() => setAbierto(true)}>
            Registrar oficio al CPD
          </button>
        )}
      </div>
      <p className="nota">
        Versión aceptada por las autoridades. Registre el código y la fecha del oficio con que se
        remitió al CPD; una remisión posterior (por ejemplo, una corrección autorizada) se agrega
        sin borrar la anterior.
      </p>
      <TablaDatos
        titulo="Oficios al CPD"
        total={v.oficios.length}
        filas={v.oficios}
        clave={(o: OficioCpd) => o.id}
        vacio="Aún no se registró el oficio de remisión."
        columnas={[
          { titulo: 'Código del oficio', celda: (o) => o.codigo },
          { titulo: 'Fecha', celda: (o) => fecha(o.fecha) },
          { titulo: 'Observación', celda: (o) => o.observacion ?? '—' },
          {
            titulo: 'Registro',
            celda: (o) => (
              <>
                <span className="celda-principal">{o.registradoPor.nombreCompleto}</span>
                <span className="celda-secundaria">{fechaHora(o.registradoEn)}</span>
              </>
            ),
          },
        ]}
      />
      {abierto && (
        <FormularioOficio
          detalle={detalle}
          onCerrar={() => setAbierto(false)}
          onRegistrado={(d) => {
            onRegistrado(d);
            setAbierto(false);
            notificar('Oficio al CPD registrado.');
          }}
          onSesionTerminada={onSesionTerminada}
        />
      )}
    </section>
  );
}

function FormularioOficio({
  detalle,
  onCerrar,
  onRegistrado,
  onSesionTerminada,
}: Readonly<{
  detalle: DetalleMesaCurso;
  onCerrar: () => void;
  onRegistrado: (d: DetalleMesaCurso) => void;
  onSesionTerminada: (error: ErrorApi) => void;
}>) {
  const [codigo, setCodigo] = useState('');
  const [dia, setDia] = useState('');
  const [observacion, setObservacion] = useState('');
  const [enviando, setEnviando] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);

  async function enviar() {
    setEnviando(true);
    setError(undefined);
    try {
      onRegistrado(
        await registrarOficioMesa(detalle.registro.id, detalle.seleccionada.version.numero, {
          codigo: codigo.trim(),
          fecha: dia,
          observacion: observacion.trim() || null,
        }),
      );
    } catch (err) {
      manejar(err);
      setEnviando(false);
    }
  }

  return (
    <CajonFormulario
      titulo="Registrar oficio al CPD"
      subtitulo={`Versión ${detalle.seleccionada.version.numero}, aceptada. Indique el código tal como figura en el oficio emitido.`}
      sucio={[codigo, dia, observacion].some((x) => x !== '')}
      ocupado={enviando}
      error={error}
      textoEnviar="Registrar oficio"
      onEnviar={() => void enviar()}
      onCerrar={onCerrar}
    >
      <Campo id="oficio-codigo" etiqueta="Código del oficio">
        <input
          id="oficio-codigo"
          required
          maxLength={60}
          value={codigo}
          onChange={(e) => setCodigo(e.target.value)}
        />
      </Campo>
      <Campo id="oficio-fecha" etiqueta="Fecha del oficio">
        <input
          id="oficio-fecha"
          type="date"
          required
          value={dia}
          onChange={(e) => setDia(e.target.value)}
        />
      </Campo>
      <Campo id="oficio-observacion" etiqueta="Observación" opcional>
        <textarea
          id="oficio-observacion"
          rows={2}
          maxLength={500}
          value={observacion}
          onChange={(e) => setObservacion(e.target.value)}
        />
      </Campo>
    </CajonFormulario>
  );
}
