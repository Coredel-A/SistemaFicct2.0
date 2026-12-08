package bo.edu.uagrm.ficct.api.correspondencia;

/**
 * Vínculos entre registros de correspondencia. Catálogo mínimo revisable: FEAT-CORR-001 confirma la
 * reiterativa relacionada con el original y la necesidad general de relacionar registros; los demás
 * tipos de vínculo están por validar.
 */
public enum TipoRelacion {
  /** El origen es una reiterativa del destino (oficio original). */
  REITERATIVA_DE,
  /** Relación general entre dos registros. */
  RELACIONADA_CON
}
