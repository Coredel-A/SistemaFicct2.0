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

    EnumSet<Permiso> director =
        EnumSet.of(Permiso.CONSULTAR_SESION_PROPIA, Permiso.ADMINISTRAR_CUENTAS);
    director.addAll(correspondencia);
    MATRIZ.put(Perfil.DIRECTOR, Set.copyOf(director));

    EnumSet<Permiso> operativo = EnumSet.of(Permiso.CONSULTAR_SESION_PROPIA);
    operativo.addAll(correspondencia);
    MATRIZ.put(Perfil.COORDINACION, Set.copyOf(operativo));
    MATRIZ.put(Perfil.SECRETARIA, Set.copyOf(operativo));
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
