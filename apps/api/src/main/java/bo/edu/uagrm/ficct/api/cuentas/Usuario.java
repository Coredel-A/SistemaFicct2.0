package bo.edu.uagrm.ficct.api.cuentas;

import bo.edu.uagrm.ficct.api.seguridad.Perfil;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

/** Cuenta interna. No se elimina: se desactiva y conserva su historial (DEC-T-004). */
@Entity
@Table(name = "usuarios")
public class Usuario {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "nombre_usuario", nullable = false, updatable = false, length = 64)
  private String nombreUsuario;

  @Column(name = "nombre_completo", nullable = false, length = 150)
  private String nombreCompleto;

  @Enumerated(EnumType.STRING)
  @Column(name = "perfil", nullable = false, length = 30)
  private Perfil perfil;

  @Column(name = "hash_contrasena", nullable = false)
  private String hashContrasena;

  @Column(name = "activo", nullable = false)
  private boolean activo;

  @Column(name = "creado_en", nullable = false, updatable = false)
  private Instant creadoEn;

  @Column(name = "creado_por_id", updatable = false)
  private Long creadoPorId;

  @Column(name = "desactivado_en")
  private Instant desactivadoEn;

  @Column(name = "desactivado_por_id")
  private Long desactivadoPorId;

  @Version
  @Column(name = "version", nullable = false)
  private long version;

  protected Usuario() {}

  static Usuario nuevo(
      String nombreUsuario,
      String nombreCompleto,
      Perfil perfil,
      String hashContrasena,
      Instant creadoEn,
      Long creadoPorId) {
    Usuario usuario = new Usuario();
    usuario.nombreUsuario = nombreUsuario;
    usuario.nombreCompleto = nombreCompleto;
    usuario.perfil = perfil;
    usuario.hashContrasena = hashContrasena;
    usuario.activo = true;
    usuario.creadoEn = creadoEn;
    usuario.creadoPorId = creadoPorId;
    return usuario;
  }

  void desactivar(Instant ahora, Long desactivadoPorId) {
    this.activo = false;
    this.desactivadoEn = ahora;
    this.desactivadoPorId = desactivadoPorId;
  }

  public Long getId() {
    return id;
  }

  public String getNombreUsuario() {
    return nombreUsuario;
  }

  public String getNombreCompleto() {
    return nombreCompleto;
  }

  public Perfil getPerfil() {
    return perfil;
  }

  public String getHashContrasena() {
    return hashContrasena;
  }

  public boolean isActivo() {
    return activo;
  }

  public Instant getCreadoEn() {
    return creadoEn;
  }

  public Instant getDesactivadoEn() {
    return desactivadoEn;
  }
}
