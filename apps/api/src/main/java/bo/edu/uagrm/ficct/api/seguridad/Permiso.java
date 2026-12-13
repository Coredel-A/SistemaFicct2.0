package bo.edu.uagrm.ficct.api.seguridad;

/**
 * Permisos de las operaciones implementadas hasta ahora.
 *
 * <p>Solo se declaran permisos de operaciones que existen en el código. Cada incremento añade los
 * suyos a esta enumeración y a {@link MatrizPermisos}.
 */
public enum Permiso {
  /** Consultar la propia sesión (CU-01). */
  CONSULTAR_SESION_PROPIA,

  /** Listar, crear y desactivar cuentas de Coordinación y Secretaría/Auxiliar (CU-02). */
  ADMINISTRAR_CUENTAS,

  /** Consultar y buscar correspondencia, su historial, alertas internas y adjuntos (CU-08). */
  CONSULTAR_CORRESPONDENCIA,

  /**
   * Registrar correspondencia, adjuntos, actuaciones, respuestas externas, reiterativas, relaciones
   * y fechas de seguimiento (CU-05, CU-06, CU-07).
   */
  REGISTRAR_CORRESPONDENCIA,

  /**
   * Corregir metadatos de un oficio con historial del valor anterior y nuevo, motivo, actor y fecha
   * (base provisional de FEAT-CORR-001). Corresponde a "modificar" / "modificar metadatos" de la
   * fila "Correspondencia y documentos" de la matriz inicial.
   */
  CORREGIR_CORRESPONDENCIA,

  /**
   * Anular un oficio conservando el registro y su evidencia. <strong>Ningún perfil lo
   * tiene:</strong> la matriz vigente no autoriza la anulación; queda denegada hasta que
   * Dirección/Secretaría definan quién puede anular.
   */
  ANULAR_CORRESPONDENCIA,

  /**
   * Consultar solicitudes estudiantiles y casos especiales, su historial, adjuntos, el catálogo de
   * requisitos, el límite de materias vigente y su historial, y los cupos de referencia (CU-12;
   * fila "Trámites y casos especiales" y "Parámetros críticos y catálogos globales: consultar").
   */
  CONSULTAR_SOLICITUDES,

  /**
   * Registrar solicitudes recibidas, observaciones, actuaciones, documentos, derivaciones y
   * respuestas externas, y verificar requisitos (CU-09, CU-10, CU-34). Registrar no es aprobar: no
   * incluye decisiones.
   */
  REGISTRAR_SOLICITUDES,

  /** Corregir los datos de una solicitud, con motivo e historial (provisional, DEC-F-011). */
  CORREGIR_SOLICITUDES,

  /** Anular una solicitud conservándola (provisional: solo el Director). */
  ANULAR_SOLICITUDES,

  /**
   * Registrar lo que resolvieron las autoridades (CU-11, DEC-F-016). Las entrevistas la atribuyen
   * al Director, solo o en reunión con el Decano y el Vicedecano.
   */
  REGISTRAR_DETERMINACIONES,

  /**
   * Pasar solicitudes a revisión y darlas por finalizadas. Corresponde a "gestionar y revisar
   * casos". No incluye registrar lo que resolvieron las autoridades.
   */
  REVISAR_SOLICITUDES,

  /**
   * Crear temporadas de recepción y cambiar sus fechas, con el documento que las autoriza (CU-13,
   * DEC-F-020).
   */
  ADMINISTRAR_TEMPORADAS,

  /**
   * Registrar versiones del catálogo de requisitos por tipo de trámite (CU-13; catálogo global).
   */
  ADMINISTRAR_CATALOGO_REQUISITOS,

  /** Cambiar el límite provisional de materias de casos especiales con historial (CU-14). */
  CONFIGURAR_LIMITE_MATERIAS,

  /**
   * Consultar las versiones de la malla curricular y su vista por semestre (Incremento 4, MOD-08;
   * CU-18 y CU-20 en consulta). Fila "Planificación, mesas, cursos, migraciones y cobertura
   * docente": los tres perfiles consultan.
   */
  CONSULTAR_MALLA,

  /**
   * Registrar una versión completa de la malla curricular (CU-18: "Dirección administra la malla
   * como propuesta inicial"). Los permisos de revisión/publicación siguen pendientes (DEC-F-023).
   */
  ADMINISTRAR_MALLA,

  /**
   * Consultar el directorio mínimo de docentes activos y su historial de vigencias (Incremento 4,
   * MOD-09; CU-18 en lo relativo a docentes). No incluye postulantes ni CV (MOD-10).
   */
  CONSULTAR_DOCENTES,

  /**
   * Registrar docentes en el directorio y eventos de vigencia con su fuente. Base provisional: fila
   * "Planificación … y cobertura docente" (Director y Coordinación crean y actualizan); los
   * permisos definitivos están pendientes (DEC-F-024).
   */
  ADMINISTRAR_DOCENTES,

  /** Consultar las ofertas por periodo, sus grupos, sesiones y advertencias (MOD-06; CU-18). */
  CONSULTAR_OFERTA,

  /**
   * Registrar una versión de oferta de un periodo, también a partir de otra (MOD-06; CU-17, CU-18;
   * RF-17, RF-18). Base provisional: Director y Coordinación. La publicación no existe (DEC-F-023).
   */
  REGISTRAR_OFERTA,

  /**
   * Registrar una corrección (versión nueva) de una oferta cuyo periodo está en curso; exige el
   * código del oficio al CPD. Solo Director (validado el 2026-12-11: las correcciones posteriores
   * requieren su autorización).
   */
  CORREGIR_OFERTA_EN_CURSO,

  /**
   * Consultar los registros de mesa examinadora, mesa extraordinaria y curso de verano, sus
   * versiones, documentos de autorización y vista previa imprimible (MOD-07; RF-19, CU-19
   * parciales).
   */
  CONSULTAR_MESAS_Y_CURSOS,

  /**
   * Registrar mesa examinadora, mesa extraordinaria y curso de verano y sus versiones (MOD-07;
   * RF-19, CU-19 parciales). Base provisional: Director y Coordinación, fila "Planificación,
   * mesas…". Los permisos definitivos siguen pendientes (DEC-F-017); no hay publicación.
   */
  REGISTRAR_MESAS_Y_CURSOS,

  /** Buscar las cartas con que los estudiantes piden mesa extraordinaria (MOD-07; CU-19). */
  CONSULTAR_CARTAS_MESA,

  /**
   * Registrar cartas de mesa extraordinaria. Los tres perfiles, confirmado por el usuario; los
   * planes los registran solo Director y Coordinación.
   */
  REGISTRAR_CARTAS_MESA,

  /** Consultar interinatos, suplencias y años sabáticos (MOD-09; DEC-F-018 provisional). */
  CONSULTAR_COBERTURA,

  /**
   * Registrar coberturas docentes y sus cambios de estado. Fila "Planificación … y cobertura
   * docente": Director y Coordinación. Registrar no es designar.
   */
  REGISTRAR_COBERTURA,

  /**
   * Consultar convocatorias de postulantes docentes, sus criterios y las postulaciones recibidas
   * (Incremento 5, MOD-10; RF-21, CU-21). Fila "Postulantes docentes y currículums": solo Director
   * en la propuesta V1. Separado del directorio de docentes activos (MOD-09).
   */
  CONSULTAR_POSTULANTES,

  /**
   * Registrar convocatorias con sus fechas y criterios, y postulaciones recibidas por correo
   * (DEC-F-014: carga manual por Dirección). Si otro perfil puede registrar datos no sensibles
   * sigue pendiente de validación.
   */
  REGISTRAR_POSTULANTES,

  /**
   * Asociar y descargar el CV completo de una postulación (DEC-F-014: "solo Dirección verá el CV
   * completo"). Se separa de {@link #CONSULTAR_POSTULANTES} para que una futura apertura de datos
   * mínimos a otros perfiles no les dé acceso al CV.
   */
  GESTIONAR_CV_POSTULANTES,

  /**
   * Registrar la recepción de una postulación que llega en físico, con su CV, sin consultarla
   * después ni descargar el CV (Validación del Incremento 5: Secretaría).
   */
  RECIBIR_POSTULACIONES,

  /** Consultar el POA: actividades, metas, avance físico y estados, sin montos (MOD-11). */
  CONSULTAR_POA,

  /** Ver montos, presupuestos y el PDF de respaldo del POA: solo Director (RNF-08). */
  VER_MONTOS_POA,

  /** Registrar la gestión del POA y sus avances (llevan montos): solo Director. */
  REGISTRAR_POA,

  /** Consultar la memoria institucional: titulados, trabajos, pasantías y eventos (MOD-12). */
  CONSULTAR_MEMORIA,

  /** Registrar en la memoria institucional (los tres perfiles). */
  REGISTRAR_MEMORIA,

  /** Dar el visto bueno a una pasantía o trabajo dirigido: solo Director. */
  DAR_VISTO_BUENO_PASANTIAS,

  /**
   * Pedir el OCR de un documento ya cargado y consultar su estado y resultado (Incremento 6,
   * MOD-13; CU-24). Además exige poder consultar el registro de origen. Provisional: los tres
   * perfiles (FEAT-DOC-001).
   */
  PROCESAR_OCR,

  /**
   * Corregir el texto extraído (versión nueva) y validarlo para que sea buscable (CU-25, RF-26).
   * Provisional: los tres perfiles; la separación entre quien corrige y quien valida está
   * pendiente.
   */
  REVISAR_OCR,

  /**
   * Incluir el texto validado de los documentos en la búsqueda de correspondencia (MOD-14; CU-26,
   * RF-27). Sin él, la búsqueda solo usa los datos del oficio.
   */
  BUSCAR_DOCUMENTOS,

  /**
   * Consultar las alertas operativas (Incremento 7, MOD-15; CU-28). Cada regla exige además
   * consultar su fuente.
   */
  CONSULTAR_ALERTAS,

  /** Anotar la atención de una alerta; exige además poder operar el registro de origen. */
  ATENDER_ALERTAS,

  /**
   * Consultar el tablero y los reportes agregados (MOD-16; RF-33, CU-30). Cada área exige además
   * consultar su fuente, y los montos del POA, {@link #VER_MONTOS_POA}.
   */
  CONSULTAR_REPORTES,

  /** Exportar los reportes que se pueden consultar. Queda auditado. */
  EXPORTAR_REPORTES,

  /**
   * Consultar el estado de las estimaciones de demanda (CU-29: Director y Coordinación). Hoy solo
   * informa por qué no las hay (DEC-T-006).
   */
  CONSULTAR_ESTIMACIONES;

  /** Autoridad de Spring Security asociada (por ejemplo, {@code PERM_ADMINISTRAR_CUENTAS}). */
  public String autoridad() {
    return "PERM_" + name();
  }
}
