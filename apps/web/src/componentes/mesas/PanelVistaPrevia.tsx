import type { DatosImprimibles } from './imprimible.ts';
import VistaImprimible from './VistaImprimible.tsx';

interface Props {
  datos: DatosImprimibles;
  /** Sesión en edición, para ubicarla en el documento. */
  resaltada?: string;
  ampliada: boolean;
  onAmpliar: () => void;
}

/** Documento preliminar junto al editor: se actualiza al escribir; ampliado ocupa todo el ancho. */
export default function PanelVistaPrevia({
  datos,
  resaltada,
  ampliada,
  onAmpliar,
}: Readonly<Props>) {
  return (
    <section
      className={`tarjeta previa${ampliada ? ' previa--ampliada' : ''}`}
      aria-labelledby="titulo-vista-previa"
    >
      <div className="sesiones__cabecera">
        <h2 id="titulo-vista-previa">Vista previa</h2>
        <button
          type="button"
          className="boton boton--secundario boton--pequeno previa__ampliar"
          onClick={onAmpliar}
        >
          {ampliada ? 'Volver a las sesiones' : 'Ampliar'}
        </button>
      </div>
      <div className="previa__hoja" tabIndex={0} role="group" aria-label="Documento preliminar">
        <VistaImprimible datos={datos} resaltada={resaltada} />
      </div>
    </section>
  );
}
