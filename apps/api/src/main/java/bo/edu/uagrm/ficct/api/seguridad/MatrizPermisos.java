package bo.edu.uagrm.ficct.api.seguridad;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Matriz fija de permisos por perfil: punto único de autorización.
 *
 * <p><strong>Valores iniciales revisables, no reglas institucionales inmutables.</strong> Esta
 * matriz aplica la propuesta provisional de {@code docs/05_USER_ROLES_AND_PERMISSIONS.md}
 * (DEC-F-011, DEC-T-004) para desarrollo. Debe validarla Dirección antes de habilitar cuentas
 * reales en producción. Se modifica mediante un cambio de código revisado y versionado, no con un
 * editor dinámico (DEC-F-012).
 *
 * <p>Todo lo que no figura aquí está denegado.
 */
public final class MatrizPermisos {

  private static final Map<Perfil, Set<Permiso>> MATRIZ = new EnumMap<>(Perfil.class);

  static {
    // "Correspondencia y documentos" (05_USER_ROLES_AND_PERMISSIONS §3): los tres perfiles
    // consultan, registran, modifican (Secretaría: "modificar metadatos") y dan seguimiento. La
    // modificación se aplica como corrección trazable. La anulación no figura en la matriz: ningún
    // perfil tiene ANULAR_CORRESPONDENCIA hasta que se valide. Sin clasificación de documentos
    // sensibles todavía.
    Set<Permiso> correspondencia =
        EnumSet.of(
            Permiso.CONSULTAR_CORRESPONDENCIA,
            Permiso.REGISTRAR_CORRESPONDENCIA,
            Permiso.CORREGIR_CORRESPONDENCIA);

    // "Trámites y casos especiales" (§3, Incremento 3): los tres perfiles registran recepción,
    // documentos, observaciones y seguimiento (incluye derivaciones y respuestas externas, CU-34) y
    // consultan. Crear temporadas y revisar corresponde a "gestionar y revisar casos" (Director y
    // Coordinación). Las determinaciones las registra el Director: según las
    // entrevistas resuelve él, solo o con el Decano y el Vicedecano (DEC-F-016). Provisional, por
    // confirmar: los tres corrigen con historial y solo el Director anula.
    Set<Permiso> solicitudes =
        EnumSet.of(
            Permiso.CONSULTAR_SOLICITUDES,
            Permiso.REGISTRAR_SOLICITUDES,
            Permiso.CORREGIR_SOLICITUDES);

    // "Parámetros críticos y catálogos globales" (§3): solo el Director administra; los demás
    // consultan (incluido en CONSULTAR_SOLICITUDES). Aplica al catálogo de requisitos (DEC-F-006),
    // y al límite de materias (CU-14, DEC-F-003).
    // "Planificación, mesas, cursos, migraciones y cobertura docente" (§3, Incremento 4): los tres
    // perfiles consultan la malla. Registrar versiones de la malla solo el Director: CU-18 y
    // FEAT-ACAD-001 indican que Dirección la administra como propuesta inicial. Que Coordinación
    // pueda editarla o revisarla/publicarla sigue pendiente de validación (DEC-F-023).
    // Directorio de docentes (MOD-09) y oferta por periodo (MOD-06), misma fila: los tres perfiles
    // consultan; Director y Coordinación ("crear, consultar y actualizar la gestión académica
    // operativa") registran. Provisional: los permisos del directorio docente siguen pendientes
    // (DEC-F-024) y los de publicación de la oferta no existen (DEC-F-023).
    // Mesa examinadora, mesa extraordinaria y curso de verano (MOD-07), misma fila: los tres
    // consultan; Director y Coordinación registran. Provisional: permisos pendientes (DEC-F-017).
    // Quien no registra (Secretaría/Auxiliar) solo ve los planes aceptados: lo aplica MesasService.
    Set<Permiso> malla =
        EnumSet.of(
            Permiso.CONSULTAR_MALLA,
            Permiso.CONSULTAR_DOCENTES,
            Permiso.CONSULTAR_OFERTA,
            Permiso.CONSULTAR_MESAS_Y_CURSOS,
            Permiso.CONSULTAR_COBERTURA,
            // Cartas de mesa extraordinaria: los tres perfiles las registran y consultan.
            Permiso.CONSULTAR_CARTAS_MESA,
            Permiso.REGISTRAR_CARTAS_MESA);
    Set<Permiso> planificacion =
        EnumSet.of(
            Permiso.ADMINISTRAR_DOCENTES,
            Permiso.REGISTRAR_OFERTA,
            Permiso.REGISTRAR_MESAS_Y_CURSOS,
            Permiso.REGISTRAR_COBERTURA);

    EnumSet<Permiso> director =
        EnumSet.of(
            Permiso.CONSULTAR_SESION_PROPIA,
            Permiso.ADMINISTRAR_CUENTAS,
            Permiso.REVISAR_SOLICITUDES,
            Permiso.REGISTRAR_DETERMINACIONES,
            Permiso.ANULAR_SOLICITUDES,
            Permiso.ADMINISTRAR_TEMPORADAS,
            Permiso.ADMINISTRAR_CATALOGO_REQUISITOS,
            Permiso.CONFIGURAR_LIMITE_MATERIAS);
    director.addAll(correspondencia);
    director.addAll(solicitudes);
    director.addAll(malla);
    director.add(Permiso.ADMINISTRAR_MALLA);
    director.addAll(planificacion);
    director.add(Permiso.CORREGIR_OFERTA_EN_CURSO);
    // "Postulantes docentes y currículums" (§3, Incremento 5, MOD-10): solo el Director accede a
    // postulaciones y CV; Coordinación y Secretaría/Auxiliar no tienen acceso en la propuesta V1
    // (DEC-F-014, DEC-F-011). Qué datos mínimos podrían consultar otros perfiles sigue pendiente.
    director.addAll(
        EnumSet.of(
            Permiso.CONSULTAR_POSTULANTES,
            Permiso.REGISTRAR_POSTULANTES,
            Permiso.GESTIONAR_CV_POSTULANTES));
    // Incremento 5 (Validación del 2026-12-11): POA con montos solo para el Director; memoria
    // institucional para los tres, con el visto bueno de pasantías reservado al Director.
    Set<Permiso> memoria = EnumSet.of(Permiso.CONSULTAR_MEMORIA, Permiso.REGISTRAR_MEMORIA);
    // Incremento 6 (FEAT-DOC-001, provisional): los tres perfiles procesan, revisan y buscan
    // (CU-24–CU-26; Secretaría con OCR según la Validación del Incremento 4). Cada operación exige
    // además el permiso de consulta del registro de origen; lo aplican los servicios.
    Set<Permiso> documentos =
        EnumSet.of(Permiso.PROCESAR_OCR, Permiso.REVISAR_OCR, Permiso.BUSCAR_DOCUMENTOS);
    director.addAll(
        EnumSet.of(
            Permiso.CONSULTAR_POA,
            Permiso.VER_MONTOS_POA,
            Permiso.REGISTRAR_POA,
            Permiso.DAR_VISTO_BUENO_PASANTIAS));
    director.addAll(memoria);
    director.addAll(documentos);
    // Incremento 7 (FEAT-ANA-001, provisional): CU-28 y CU-30 son de los tres perfiles; CU-29, del
    // Director y Coordinación. Los servicios exigen además el permiso sobre cada fuente.
    Set<Permiso> seguimiento =
        EnumSet.of(
            Permiso.CONSULTAR_ALERTAS,
            Permiso.ATENDER_ALERTAS,
            Permiso.CONSULTAR_REPORTES,
            Permiso.EXPORTAR_REPORTES);
    director.addAll(seguimiento);
    director.add(Permiso.CONSULTAR_ESTIMACIONES);
    MATRIZ.put(Perfil.DIRECTOR, Set.copyOf(director));

    EnumSet<Permiso> coordinacion =
        EnumSet.of(
            Permiso.CONSULTAR_SESION_PROPIA,
            Permiso.REVISAR_SOLICITUDES,
            Permiso.ADMINISTRAR_TEMPORADAS);
    coordinacion.addAll(correspondencia);
    coordinacion.addAll(solicitudes);
    coordinacion.addAll(malla);
    coordinacion.addAll(planificacion);
    coordinacion.add(Permiso.CONSULTAR_POA);
    coordinacion.addAll(memoria);
    coordinacion.addAll(documentos);
    coordinacion.addAll(seguimiento);
    coordinacion.add(Permiso.CONSULTAR_ESTIMACIONES);
    MATRIZ.put(Perfil.COORDINACION, Set.copyOf(coordinacion));

    EnumSet<Permiso> secretaria = EnumSet.of(Permiso.CONSULTAR_SESION_PROPIA);
    secretaria.addAll(correspondencia);
    secretaria.addAll(solicitudes);
    secretaria.addAll(malla);
    // Secretaría registra la recepción de postulaciones en físico, sin consultarlas.
    secretaria.add(Permiso.RECIBIR_POSTULACIONES);
    secretaria.add(Permiso.CONSULTAR_POA);
    secretaria.addAll(memoria);
    secretaria.addAll(documentos);
    secretaria.addAll(seguimiento);
    MATRIZ.put(Perfil.SECRETARIA, Set.copyOf(secretaria));
  }

  /**
   * Perfiles que el Director puede asignar al crear una cuenta. Las cuentas Director solo se crean
   * con el procedimiento de arranque (DEC-T-004, sección 4 de 05_USER_ROLES_AND_PERMISSIONS).
   */
  private static final Set<Perfil> PERFILES_ASIGNABLES =
      Set.copyOf(EnumSet.of(Perfil.COORDINACION, Perfil.SECRETARIA));

  private MatrizPermisos() {}

  public static Set<Permiso> permisosDe(Perfil perfil) {
    return MATRIZ.getOrDefault(perfil, Set.of());
  }

  public static boolean tienePermiso(Perfil perfil, Permiso permiso) {
    return permisosDe(perfil).contains(permiso);
  }

  public static Set<Perfil> perfilesAsignablesPorDirector() {
    return PERFILES_ASIGNABLES;
  }
}
