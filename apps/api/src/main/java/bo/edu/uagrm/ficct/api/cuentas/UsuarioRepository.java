package bo.edu.uagrm.ficct.api.cuentas;

import bo.edu.uagrm.ficct.api.seguridad.Perfil;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/**
 * Acceso a cuentas. Extiende {@link Repository} (no {@code JpaRepository}) para no exponer
 * operaciones de borrado: las cuentas solo se desactivan.
 */
public interface UsuarioRepository extends Repository<Usuario, Long> {

  Usuario save(Usuario usuario);

  Optional<Usuario> findById(Long id);

  Optional<Usuario> findByNombreUsuario(String nombreUsuario);

  boolean existsByNombreUsuario(String nombreUsuario);

  boolean existsByPerfil(Perfil perfil);

  Page<Usuario> findAllByOrderByNombreUsuarioAsc(Pageable pagina);

  @Query("select u.activo from Usuario u where u.id = :id")
  Optional<Boolean> consultarActivo(Long id);
}
