package bo.edu.uagrm.ficct.api.auditoria;

/** Acciones auditadas (RF-03). Se amplía en cada incremento con sus operaciones sensibles. */
public enum AccionAuditoria {
  INICIO_SESION,
  INICIO_SESION_FALLIDO,
  CIERRE_SESION,
  SESION_FINALIZADA,
  ACCESO_DENEGADO,
  CUENTA_CREADA,
  CUENTA_DESACTIVADA,
  ARRANQUE_DIRECTOR
}
