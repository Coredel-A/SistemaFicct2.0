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
                // Incremento 3: solicitudes y casos especiales. Sin PUT ni DELETE.
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/tramites",
                    "/api/tramites/**",
                    "/api/temporadas",
                    "/api/temporadas/**",
                    "/api/solicitudes",
                    "/api/solicitudes/**",
                    "/api/casos-especiales/limite-materias")
                .hasAuthority(Permiso.CONSULTAR_SOLICITUDES.autoridad())
                .requestMatchers(HttpMethod.POST, "/api/tramites/*/requisitos")
                .hasAuthority(Permiso.ADMINISTRAR_CATALOGO_REQUISITOS.autoridad())
                .requestMatchers(HttpMethod.POST, "/api/temporadas", "/api/temporadas/*/fechas")
                .hasAuthority(Permiso.ADMINISTRAR_TEMPORADAS.autoridad())
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/temporadas/*/revision",
                    "/api/solicitudes/*/revision",
                    "/api/solicitudes/*/finalizacion")
                .hasAuthority(Permiso.REVISAR_SOLICITUDES.autoridad())
                .requestMatchers(HttpMethod.POST, "/api/solicitudes/*/determinaciones")
                .hasAuthority(Permiso.REGISTRAR_DETERMINACIONES.autoridad())
                .requestMatchers(HttpMethod.POST, "/api/solicitudes/*/correcciones")
                .hasAuthority(Permiso.CORREGIR_SOLICITUDES.autoridad())
                .requestMatchers(HttpMethod.POST, "/api/solicitudes/*/anulacion")
                .hasAuthority(Permiso.ANULAR_SOLICITUDES.autoridad())
                .requestMatchers(HttpMethod.POST, "/api/solicitudes", "/api/solicitudes/**")
                .hasAuthority(Permiso.REGISTRAR_SOLICITUDES.autoridad())
                .requestMatchers(HttpMethod.POST, "/api/casos-especiales/limite-materias")
                .hasAuthority(Permiso.CONFIGURAR_LIMITE_MATERIAS.autoridad())
                // Incremento 4, MOD-08: borradores de malla, solo Director. Es lo único editable.
                .requestMatchers(
                    "/api/mallas/lectura", "/api/mallas/borradores", "/api/mallas/borradores/**")
                .hasAuthority(Permiso.ADMINISTRAR_MALLA.autoridad())
                // Incremento 4, MOD-08: malla curricular versionada. Sin PUT ni DELETE.
                .requestMatchers(HttpMethod.GET, "/api/mallas", "/api/mallas/**")
                .hasAuthority(Permiso.CONSULTAR_MALLA.autoridad())
                // Vigencia y equivalencias: solo Director (DEC-F-023, validado el 2026-12-11).
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/mallas",
                    "/api/mallas/*/vigencia",
                    "/api/mallas/*/vigencia/retiro",
                    "/api/mallas/equivalencias",
                    "/api/mallas/equivalencias/*/anulacion")
                .hasAuthority(Permiso.ADMINISTRAR_MALLA.autoridad())
                // Incremento 4, MOD-09: directorio de docentes activos. Sin PUT ni DELETE.
                .requestMatchers(HttpMethod.GET, "/api/docentes", "/api/docentes/**")
                .hasAuthority(Permiso.CONSULTAR_DOCENTES.autoridad())
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/docentes",
                    "/api/docentes/*/vigencias",
                    "/api/docentes/*/datos")
                .hasAuthority(Permiso.ADMINISTRAR_DOCENTES.autoridad())
                // Incremento 4, MOD-06: oferta por periodo. Sin PUT ni DELETE.
                .requestMatchers(HttpMethod.GET, "/api/ofertas", "/api/ofertas/**")
                .hasAuthority(Permiso.CONSULTAR_OFERTA.autoridad())
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/ofertas",
                    "/api/ofertas/*/estado",
                    "/api/ofertas/*/documentos")
                .hasAuthority(Permiso.REGISTRAR_OFERTA.autoridad())
                // Incremento 4, MOD-07: mesas examinadora y extraordinaria, curso de verano.
                // Sin PUT ni DELETE.
                .requestMatchers(HttpMethod.GET, "/api/mesas-cursos", "/api/mesas-cursos/**")
                .hasAuthority(Permiso.CONSULTAR_MESAS_Y_CURSOS.autoridad())
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/mesas-cursos",
                    "/api/mesas-cursos/*/versiones",
                    "/api/mesas-cursos/*/versiones/*/estado",
                    "/api/mesas-cursos/*/versiones/*/oficios")
                .hasAuthority(Permiso.REGISTRAR_MESAS_Y_CURSOS.autoridad())
                // Cartas de estudiantes que piden mesa extraordinaria. Sin PUT ni DELETE.
                .requestMatchers(HttpMethod.GET, "/api/cartas-mesa", "/api/cartas-mesa/**")
                .hasAuthority(Permiso.CONSULTAR_CARTAS_MESA.autoridad())
                .requestMatchers(HttpMethod.POST, "/api/cartas-mesa")
                .hasAuthority(Permiso.REGISTRAR_CARTAS_MESA.autoridad())
                // Incremento 4, MOD-09: cobertura docente. Sin PUT ni DELETE.
                .requestMatchers(HttpMethod.GET, "/api/coberturas", "/api/coberturas/**")
                .hasAuthority(Permiso.CONSULTAR_COBERTURA.autoridad())
                .requestMatchers(HttpMethod.POST, "/api/coberturas", "/api/coberturas/*/estado")
                .hasAuthority(Permiso.REGISTRAR_COBERTURA.autoridad())
                // Incremento 5, MOD-10: convocatorias y postulaciones docentes. Solo Dirección
                // (DEC-F-014); el CV exige además su propio permiso. Sin PUT ni DELETE.
                // Secretaría ve solo las convocatorias (para registrar una recepción en físico),
                // nunca las postulaciones (Validación del Incremento 5).
                .requestMatchers(HttpMethod.GET, "/api/convocatorias-docentes/*/postulaciones")
                .hasAuthority(Permiso.CONSULTAR_POSTULANTES.autoridad())
                .requestMatchers(
                    HttpMethod.GET, "/api/convocatorias-docentes", "/api/convocatorias-docentes/*")
                .hasAnyAuthority(
                    Permiso.CONSULTAR_POSTULANTES.autoridad(),
                    Permiso.RECIBIR_POSTULACIONES.autoridad())
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/convocatorias-docentes",
                    "/api/convocatorias-docentes/*/postulaciones",
                    "/api/convocatorias-docentes/*/estado",
                    "/api/postulaciones-docentes/*/estado",
                    "/api/postulaciones-docentes/*/curriculums")
                .hasAuthority(Permiso.REGISTRAR_POSTULANTES.autoridad())
                .requestMatchers(HttpMethod.POST, "/api/convocatorias-docentes/*/recepciones")
                .hasAuthority(Permiso.RECIBIR_POSTULACIONES.autoridad())
                .requestMatchers(HttpMethod.GET, "/api/postulaciones-docentes/configuracion-cv")
                .hasAnyAuthority(
                    Permiso.GESTIONAR_CV_POSTULANTES.autoridad(),
                    Permiso.RECIBIR_POSTULACIONES.autoridad())
                .requestMatchers(HttpMethod.GET, "/api/postulaciones-docentes/*/curriculums/*")
                .hasAuthority(Permiso.GESTIONAR_CV_POSTULANTES.autoridad())
                .requestMatchers(HttpMethod.GET, "/api/postulaciones-docentes/*")
                .hasAuthority(Permiso.CONSULTAR_POSTULANTES.autoridad())
                // Incremento 5, MOD-11: POA. Montos y PDF solo Director (lo aplica PoaService).
                .requestMatchers(HttpMethod.GET, "/api/poa", "/api/poa/**")
                .hasAuthority(Permiso.CONSULTAR_POA.autoridad())
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/poa",
                    "/api/poa/lectura",
                    "/api/poa/*/documentos",
                    "/api/poa/actividades/*/avances")
                .hasAuthority(Permiso.REGISTRAR_POA.autoridad())
                // Incremento 5, MOD-12: memoria institucional. Visto bueno de pasantías solo
                // Director (lo aplica MemoriaService). Sin PUT ni DELETE.
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/titulados",
                    "/api/titulados/**",
                    "/api/trabajos-grado",
                    "/api/trabajos-grado/**",
                    "/api/pasantias",
                    "/api/pasantias/**",
                    "/api/eventos",
                    "/api/eventos/**")
                .hasAuthority(Permiso.CONSULTAR_MEMORIA.autoridad())
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/titulados",
                    "/api/titulados/*/titulo",
                    "/api/trabajos-grado",
                    "/api/trabajos-grado/*/estado",
                    "/api/pasantias",
                    "/api/pasantias/*/estado",
                    "/api/eventos",
                    "/api/eventos/*/participantes",
                    "/api/eventos/*/documentos")
                .hasAuthority(Permiso.REGISTRAR_MEMORIA.autoridad())
                // Incremento 6 (FEAT-DOC-001): OCR y búsqueda documental. El permiso sobre el
                // registro de origen lo comprueban además los servicios.
                .requestMatchers(HttpMethod.GET, "/api/ocr/**")
                .hasAuthority(Permiso.PROCESAR_OCR.autoridad())
                .requestMatchers(HttpMethod.POST, "/api/ocr/procesamientos")
                .hasAuthority(Permiso.PROCESAR_OCR.autoridad())
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/ocr/procesamientos/*/correcciones",
                    "/api/ocr/procesamientos/*/validacion")
                .hasAuthority(Permiso.REVISAR_OCR.autoridad())
                // Incremento 7 (FEAT-ANA-001): alertas, reportes y tablero. El permiso sobre cada
                // fuente lo comprueban además los servicios.
                .requestMatchers(HttpMethod.GET, "/api/alertas")
                .hasAuthority(Permiso.CONSULTAR_ALERTAS.autoridad())
                .requestMatchers(HttpMethod.POST, "/api/alertas/atenciones")
                .hasAuthority(Permiso.ATENDER_ALERTAS.autoridad())
                .requestMatchers(HttpMethod.GET, "/api/reportes/estimaciones")
                .hasAuthority(Permiso.CONSULTAR_ESTIMACIONES.autoridad())
                .requestMatchers(HttpMethod.GET, "/api/reportes/*/csv")
                .hasAuthority(Permiso.EXPORTAR_REPORTES.autoridad())
                .requestMatchers(HttpMethod.GET, "/api/reportes/*")
                .hasAuthority(Permiso.CONSULTAR_REPORTES.autoridad())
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
