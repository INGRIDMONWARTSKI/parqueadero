# Resumen Funcional - DemoParck

## 1) Vision General

DemoParck es una aplicacion JavaFX para gestion de parqueadero con autenticacion por roles, registro de entradas/salidas, mapa de ocupacion, reportes y soporte de impresion en impresora termica POS-80.

El flujo principal es:

1. Login de usuario.
2. Acceso a dashboard con metricas y navegacion.
3. Registro de entrada y salida de vehiculos.
4. Visualizacion de estado del parqueadero.
5. Consulta de reportes por rango de fechas.
6. Administracion de usuarios (segun rol).

---

## 2) Arquitectura Funcional

- **UI**: JavaFX + FXML por modulo.
- **Controladores**: logica de negocio por pantalla (`controllers`).
- **BD**: MySQL via JDBC (`DatabaseConnection`).
- **Seguridad funcional**: RBAC por rol (`ADMIN`, `SUPER_ADMIN`, `OPERADOR`).
- **Tema visual**: claro/oscuro persistente (`AppTheme` + `ToggleSwitch`).
- **Hardware**: integracion serial con Arduino (`ArduinoService`) en modulo de parqueadero.
- **Impresion**: tickets en impresora POS-80 desde entrada y salida.

---

## 3) Inicio, Sesion y Navegacion

## App

- La app inicia en `login-view.fxml`.
- Guarda `usuarioActual` en memoria para aplicar permisos.
- Navega vistas con `App.setRoot(...)`.
- Aplica tema global al cargar escenas (`AppTheme.applyTo(...)`).

## Login (`LoginController`)

- Valida campos usuario/clave.
- Consulta tabla `usuarios` (`username`, `password`, `rol`).
- Si autentica, guarda usuario en `App.usuarioActual`.
- Redirige a dashboard.
- Si falla, muestra alerta.

## Dashboard (`DashboardController`)

- Muestra metricas principales:
  - cupos totales,
  - ocupados,
  - disponibles,
  - promedio de estadia.
- Refresca datos automaticamente cada 15 segundos.
- Permite cambiar vista de mapa entre carros y motos.
- Navega a:
  - entrada,
  - salida,
  - usuarios,
  - reportes,
  - parqueadero.
- Aplica restricciones visuales por rol (oculta botones no permitidos).
- Permite cerrar sesion y salir del sistema.

---

## 4) Seguridad y Permisos (RBAC)

Control centralizado en `RBAC`:

- `puedeGestionarUsuarios()`: solo `ADMIN` y `SUPER_ADMIN`.
- `puedeVerReportes()`: solo `ADMIN` y `SUPER_ADMIN`.

Aplicacion funcional:

- En dashboard se ocultan botones de `Usuarios` y `Reportes` segun permisos.
- En controladores sensibles tambien hay validacion logica para evitar acceso directo por URL/FXML.

---

## 5) Modulo de Entrada (`EntradaController`)

### Funcionalidad principal

- Captura placa y tipo de vehiculo.
- Convierte placa a mayusculas automaticamente.
- Valida formato segun tipo:
  - Carro: `AAA123`
  - Moto: `AAA12B`
- Busca primer puesto libre:
  - Carros: `C01...C20`
  - Motos: `M01...M05`
- Registra en tabla `entradas` (`placa`, `tipo`, `fecha_hora`, `puesto`).

### Tarifacion base

- Carro: 3500/hora.
- Moto: 1800/hora.
- Cobro minimo: 1 hora.

### Contador visual

- Inicia contador de tiempo tras registrar entrada.
- Actualiza cada 60 segundos el valor estimado de cobro.

### Ticket de entrada

- Imprime en POS-80.
- Incluye: logo (si disponible), placa, tipo, fecha/hora.
- Incluye codigo de barras (CODE_128) de la placa.
- Usa manejo tolerante a error: si falla impresion, no detiene el flujo de registro.

---

## 6) Modulo de Salida (`SalidaController`)

### Funcionalidad principal

- Busca entrada activa por placa (sin salida registrada).
- Carga hora de entrada y calcula hora de salida actual.
- Calcula minutos, horas cobradas (redondeo hacia arriba) y total.
- Registra salida en tabla `salidas` con:
  - `entrada_id`,
  - `placa`,
  - `hora_entrada`,
  - `hora_salida`,
  - `minutos`,
  - `total`.
- Detiene contador del modulo de entrada via `AppControllerRegistry`.

### Ticket de salida

- Imprime ticket de salida en POS-80.
- Incluye:
  - logo (si disponible),
  - titulo de ticket de salida,
  - placa y tipo,
  - hora entrada/salida,
  - tiempo cobrado,
  - total,
  - mensaje de cierre: "Gracias por su visita" / "Vuelva pronto".
- La impresion no bloquea ni revierte el guardado de salida en BD.

---

## 7) Modulo de Reportes (`ReportesController`)

### Alcance

- Disponible para roles con permiso de reportes (`ADMIN` y `SUPER_ADMIN`).

### Funcionalidad

- Filtra por rango de fechas (`fechaInicio`/`fechaFin`).
- Consulta tabla `salidas` por `hora_salida`.
- Llena tabla de detalle:
  - placa,
  - entrada,
  - salida,
  - total.
- Calcula resumen:
  - total recaudado,
  - cantidad de vehiculos,
  - promedio por vehiculo.
- Calcula estadisticas:
  - total generado,
  - tipo mas frecuente,
  - promedio de tiempo,
  - placa mas frecuente.
- Muestra graficos:
  - dentro vs salidos,
  - vehiculos por dia,
  - ingresos por dia,
  - distribucion por tipo (pie chart).
- Exporta a Excel (`.xlsx`) con Apache POI.

---

## 8) Modulo de Usuarios (`UsuariosController`)

### Funcionalidad

- Lista usuarios desde BD (`username`, `password`, `rol`).
- Permite crear/actualizar con `INSERT ... ON DUPLICATE KEY UPDATE`.
- Permite eliminar usuario seleccionado.

### Reglas de negocio

- Solo roles autorizados pueden gestionar usuarios.
- `OPERADOR` no puede administrar usuarios.
- No se permite crear `SUPER_ADMIN` desde este modulo.
- No se permite eliminar el usuario actualmente logueado.
- Roles que se pueden asignar:
  - `SUPER_ADMIN` puede crear `ADMIN` y `OPERADOR`.
  - `ADMIN` puede crear `OPERADOR`.

---

## 9) Mapa y Estado de Parqueadero

## Mapa Logico (`MapaController`)

- Construye mapa dinamico desde BD:
  - Carros: 24 cupos (`8x3`),
  - Motos: 6 cupos (`3x2`).
- Determina ocupacion por entradas activas (sin salida).
- Muestra estado visual de cada puesto (libre/ocupado).
- Al hacer clic en cupo ocupado muestra datos de la entrada.

## Estado por Sensor (`ParqueaderoController`)

- Se conecta al Arduino en `COM3` (9600 baudios).
- Interpreta mensajes `OCUPADO`/`DESOCUPADO`.
- Cambia estado general del parqueadero y del slot monitoreado (`A1`).
- Mantiene sincronia visual con estilos CSS.

---

## 10) Base de Datos y Persistencia

## Conexion

- `DatabaseConnection` usa MySQL local:
  - URL: `jdbc:mysql://localhost:3306/demoparck`
  - usuario: `root`
  - password: vacio.

## Tablas funcionalmente usadas

- `usuarios`: autenticacion y administracion de cuentas.
- `entradas`: registro de ingreso, tipo y puesto.
- `salidas`: registro de egreso, tiempo y valor cobrado.

---

## 11) Tema Visual (Claro/Oscuro)

- `AppTheme` guarda preferencia en `Preferences` del sistema.
- Cada vista con `ToggleSwitch` se enlaza via `bindToggleSwitch(...)`.
- El cambio de tema se aplica de forma inmediata sin reiniciar.

---

## 12) Integraciones Externas

- **Impresion termica**: Java AWT print + deteccion de impresora POS-80.
- **Codigo de barras**: ZXing (CODE_128).
- **Exportacion Excel**: Apache POI.
- **Puerto serial**: jSerialComm (Arduino).

---

## 13) Flujo Funcional Resumido (End-to-End)

1. Usuario inicia sesion (con rol).
2. Dashboard carga metricas y mapa.
3. En entrada:
   - valida placa,
   - asigna puesto,
   - guarda entrada,
   - imprime ticket.
4. En salida:
   - busca entrada activa,
   - calcula cobro,
   - guarda salida,
   - imprime ticket de salida,
   - detiene contador de entrada.
5. En reportes:
   - filtra por fechas,
   - muestra tabla, KPIs, graficos,
   - exporta a Excel.
6. En usuarios:
   - administra cuentas segun rol.

---

## 14) Notas Funcionales Relevantes

- El sistema aplica permisos tanto en UI (visibilidad) como en logica de controladores.
- Si la impresion falla, el sistema continua el flujo principal de negocio (registro en BD).
- El estado de cupos operativos en dashboard y mapa depende de entradas activas sin salida asociada.

