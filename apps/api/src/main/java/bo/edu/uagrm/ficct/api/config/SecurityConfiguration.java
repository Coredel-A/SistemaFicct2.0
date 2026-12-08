package bo.edu.uagrm.ficct.api.config;

import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.cuentas.PoliticaContrasena;
import bo.edu.uagrm.ficct.api.cuentas.UsuarioRepository;
import bo.edu.uagrm.ficct.api.seguridad.EscritorRespuestas;
import bo.edu.uagrm.ficct.api.seguridad.FiltroPoliticaSesion;
import bo.edu.uagrm.ficct.api.seguridad.ManejadoresSeguridad;
import bo.edu.uagrm.ficct.api.seguridad.Permiso;
import bo.edu.uagrm.ficct.api.seguridad.PoliticaSesion;
import java.time.Clock;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.DelegatingSecurityContextRepository;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.context.SecurityContextRepository;

/**
 * Seguridad de la API (ADR-011, RNF-03): sesión en servidor con cookie {@code HttpOnly}, CSRF,
 * autorización por permisos de {@link bo.edu.uagrm.ficct.api.seguridad.MatrizPermisos} y denegación
 * por defecto de todo lo no declarado.
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
public class SecurityConfiguration {

  @Bean
  PasswordEncoder codificadorContrasenas(PoliticaContrasena politica) {
    // DelegatingPasswordEncoder antepone {bcrypt} al hash y permite migrar de algoritmo sin
    // invalidar contraseñas existentes (RNF-04).
    return new DelegatingPasswordEncoder(
        "bcrypt", Map.of("bcrypt", new BCryptPasswordEncoder(politica.costeBcrypt())));
  }

  @Bean
  AuthenticationManager gestorAutenticacion(
      UserDetailsService cuentas, PasswordEncoder codificador) {
    DaoAuthenticationProvider proveedor = new DaoAuthenticationProvider(cuentas);
    proveedor.setPasswordEncoder(codificador);
    ProviderManager gestor = new ProviderManager(proveedor);
    gestor.setEraseCredentialsAfterAuthentication(true);
    return gestor;
  }

  @Bean
  SecurityContextRepository repositorioContextoSeguridad() {
    return new DelegatingSecurityContextRepository(
        new RequestAttributeSecurityContextRepository(),
        new HttpSessionSecurityContextRepository());
  }

  @Bean
  @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
  SecurityFilterChain cadenaSeguridad(
      HttpSecurity http,
      SecurityContextRepository repositorioContexto,
      ManejadoresSeguridad manejadores,
      PoliticaSesion politicaSesion,
      UsuarioRepository usuarios,
      RegistroAuditoria auditoria,
      EscritorRespuestas respuestas,
      Clock reloj)
      throws Exception {
    String sesionPropia = Permiso.CONSULTAR_SESION_PROPIA.autoridad();
    String administrarCuentas = Permiso.ADMINISTRAR_CUENTAS.autoridad();
    String consultarCorrespondencia = Permiso.CONSULTAR_CORRESPONDENCIA.autoridad();
    String registrarCorrespondencia = Permiso.REGISTRAR_CORRESPONDENCIA.autoridad();
    String corregirCorrespondencia = Permiso.CORREGIR_CORRESPONDENCIA.autoridad();
    String anularCorrespondencia = Permiso.ANULAR_CORRESPONDENCIA.autoridad();

    http.authorizeHttpRequests(auth ->
            auth.requestMatchers("/actuator/health", "/actuator/health/**", "/error")
                .permitAll()
                .requestMatchers(HttpMethod.GET, "/api/auth/csrf")
                .permitAll()
                .requestMatchers(HttpMethod.POST, "/api/auth/login")
                .permitAll()
                .requestMatchers(HttpMethod.GET, "/api/auth/sesion")
                .hasAuthority(sesionPropia)
                .requestMatchers(HttpMethod.POST, "/api/auth/logout")
                .authenticated()
                .requestMatchers("/api/cuentas", "/api/cuentas/**")
                .hasAuthority(administrarCuentas)
                .requestMatchers(HttpMethod.GET, "/api/correspondencia", "/api/correspondencia/**")
                .hasAuthority(consultarCorrespondencia)
                .requestMatchers(HttpMethod.POST, "/api/correspondencia/*/correcciones")
                .hasAuthority(corregirCorrespondencia)
                .requestMatchers(HttpMethod.POST, "/api/correspondencia/*/anulacion")
                .hasAuthority(anularCorrespondencia)
                .requestMatchers(HttpMethod.POST, "/api/correspondencia", "/api/correspondencia/**")
                .hasAuthority(registrarCorrespondencia)
                .requestMatchers(HttpMethod.PUT, "/api/correspondencia/**")
                .hasAuthority(registrarCorrespondencia)
                .anyRequest()
                .denyAll())
        .csrf(csrf -> csrf.spa())
        .securityContext(contexto -> contexto.securityContextRepository(repositorioContexto))
        .requestCache(cache -> cache.disable())
        .exceptionHandling(excepciones ->
            excepciones
                .authenticationEntryPoint(manejadores.noAutenticado())
                .accessDeniedHandler(manejadores.accesoDenegado()))
        .addFilterAfter(
            new FiltroPoliticaSesion(politicaSesion, usuarios, auditoria, respuestas, reloj),
            SecurityContextHolderFilter.class)
        .httpBasic(AbstractHttpConfigurer::disable)
        .formLogin(AbstractHttpConfigurer::disable)
        .logout(AbstractHttpConfigurer::disable);
    return http.build();
  }
}
