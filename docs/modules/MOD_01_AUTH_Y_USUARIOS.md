# MOD_01_AUTH_Y_USUARIOS.md
# Especificación del Módulo: Acceso, Usuarios y Auditoría (borrador)

> **Estado:** Este documento conserva detalles de un diseño anterior. Los roles actuales son Director, Coordinación Académica y Secretaría/Auxiliar. La matriz exacta de permisos, el alta por invitación, la transferencia de autoridad y la regla de un único Director activo no están validadas; los endpoints, pantallas y criterios específicos de esas funciones no son compromisos aprobados. No habilitar usuarios externos en el alcance actual.

## 1. Alcance y Casos de Uso Vinculados
Este módulo cubre el inicio de sesión del personal interno, autorización centralizada y trazabilidad de operaciones. Los flujos de invitación, transferencia de autoridad y administración dinámica de permisos son opciones pendientes de validación.

* **Requisitos del Proyecto:** RF-01 al RF-05 y RF-21.
* **Casos de Uso IEEE 830 / RUP:**
  * `CU-01`: Gestionar cuenta y acceso (Login y Perfil).
  * `CU-02`: Gestionar roles y permisos institucionales.
  * `CU-03`: Consultar bitácora de auditoría inmutable.
  * `CU-04`: Transferir autoridad de Dirección de Carrera.
  * `CU-05`: Gestionar invitaciones institucionales de acceso.

---

## 2. Reglas y propuestas

La autorización debe verificarse en el backend. Las responsabilidades de Director y Coordinación se traslapan en varias funciones, y la Secretaría participa en consultas/reportes según confirme la Dirección. No se asignará una exclusividad por rol hasta aprobar la matriz de permisos.

Los puntos siguientes son hipótesis heredadas, no reglas implementables:
1. **Unicidad de Director activo:** Pendiente de validar; no crear un índice único con este propósito hasta confirmarlo.
2. **Transferencia de Autoridad de Dirección:**
   * Debe ejecutarse bajo una **única transacción ACID** (`@Transactional(isolation = Isolation.SERIALIZABLE)`).
   * Exige la verificación estricta de la contraseña actual del Director saliente.
   * En el mismo instante transaccional:
     1. El Director entrante adquiere `ROLE_DIRECTOR`.
     2. El Director saliente es degradado/desactivado de la Dirección.
     3. Se inserta el registro histórico en `historial_transferencia_direccion` con el código de resolución facultativa de respaldo.
     4. Se registra el evento `TRANSFERENCIA` en `bitacora_auditoria`.
3. **Invitaciones Temporales:**
   * Solo el Director puede emitir invitaciones para nuevo personal administrativo.
   * Cada invitación genera un token UUID único con expiración automática a las 48 horas.
   * Una vez aceptada o revocada, no puede reutilizarse.
4. **Protección de la Auditoría:**
   * Ningún usuario (ni siquiera el Director) puede modificar o eliminar registros de `bitacora_auditoria`.
   * Prohibido crear endpoints o métodos de repositorio para `UPDATE` o `DELETE` sobre esta tabla.

---

## 3. Especificación Técnica Backend (`core-api`)

### 3.1. Paquete y Clases Principales
* **Paquete:** `bo.edu.uagrm.ficct.sistemas.gestion.modules.auth`
* **Controladores:**
  * `AuthController` (`/api/v1/auth`): Login, perfil, aceptar invitación.
  * `UsuarioController` (`/api/v1/usuarios`): CRUD de usuarios, invitaciones y transferencia.
  * `AuditoriaController` (`/api/v1/auditoria`): Consulta paginada y filtrada.
* **Servicios:**
  * `AuthService`, `UsuarioService`, `TransferenciaDireccionService`, `AuditoriaService`.
* **Auditoría:** Registrar operaciones sensibles de acuerdo con la política que se defina; AOP y `REQUIRES_NEW` son opciones, no decisiones.

### 3.2. Endpoints candidatos
* `POST /api/v1/auth/login`: Autentica al usuario interno; sesión, expiración y claims dependen del mecanismo aprobado.
* `POST /api/v1/usuarios/transferir-direccion`: Ruta opcional, solo si se valida el procedimiento institucional y quién puede ejecutarlo.
* `POST /api/v1/usuarios/invitaciones`: Ruta opcional, solo si se confirma el alta mediante invitación.
* `GET /api/v1/auditoria`: Consulta con filtros autorizados según la política de auditoría y matriz de permisos.

---

## 4. Especificación Técnica Frontend (`web-client`)

### 4.1. Módulo `features/auth/`
* **Páginas:**
  * `LoginPage.tsx`: Formulario centrado con identidad institucional UAGRM, inputs para correo y contraseña, mensajes de error amigables.
  * `AceptarInvitacionPage.tsx`: Vista accesible mediante enlace temporal `/invitacion?token={uuid}` donde el nuevo funcionario define su contraseña y completa sus datos.
* **Componentes:**
  * `LoginForm.tsx` con validación Zod.
  * `TransferirDireccionModal.tsx`: Modal con advertencia visual roja, campo para seleccionar nuevo director, resolución de respaldo y re-ingreso obligatorio de la contraseña actual del Director saliente.
  * `UsuariosTable.tsx`: Tabla con filtros y botón para enviar invitación.
  * `AuditoriaViewer.tsx`: Tabla de bitácora con badges para acciones (`CREATE`, `UPDATE`, `DELETE`, `LOGIN_OK`, `LOGIN_FAIL`, `STATE_CHANGE`, `TRANSFERENCIA`) y visor de cambios JSON antes/después en modal.

---

## 5. Pruebas y Criterios de Aceptación
1. Intentar crear un segundo usuario activo con `ROLE_DIRECTOR` debe fallar con error de integridad de BD.
2. Transferir dirección con contraseña incorrecta debe devolver `HTTP 401 Unauthorized` sin alterar ningún rol.
3. El login con credenciales erróneas debe registrar `LOGIN_FAIL` en la bitácora con la IP origen.
4. El rol `ROLE_AUXILIAR` al intentar consultar `/api/v1/auditoria` debe recibir `HTTP 403 Forbidden`.
